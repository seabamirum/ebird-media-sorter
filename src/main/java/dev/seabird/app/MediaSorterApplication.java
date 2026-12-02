package dev.seabird.app;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ResourceBundle;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.Stage;

/**
 * JavaFX entry point for the Media Sorter application.
 *
 * <p>A single window, read top to bottom: choose the input files, set the
 * options, run, then open the results. Options are disabled while a sort is
 * running so the shared {@link MediaSortCmd} cannot change underneath it.
 *
 * <p>UI strings come from the {@code ui} {@link ResourceBundle}. Keys that are
 * not in the bundle fall back to the English text given in this class.
 */
public class MediaSorterApplication extends Application
{
    private static final int FRAME_WIDTH = 650;
    private static final int FRAME_HEIGHT = 720;
    private static final String UI_PROPERTIES_FILE_BASE = "ui";
    private static final ExtensionFilter CSV_FILTER = new ExtensionFilter("CSV Files", "*.csv");

    /** Log area written to by the running {@link MediaSortTask}. */
    public static final TextArea OUTPUT_LOG = new TextArea();

    private final MediaSortCmd cmd = new MediaSortCmd();
    private final MediaSortResult result = new MediaSortResult();

    private ResourceBundle msgs;
    private volatile MediaSortTask task;

    private VBox form;
    private Button runBtn;
    private Button resultsBtn;
    private ProgressBar progress;
    private Label status;

    @Override
    public void start(Stage stage)
    {
        msgs = ResourceBundle.getBundle(UI_PROPERTIES_FILE_BASE);

        form = new VBox(10, createInputSection(stage), createOrganizeSection(), createAdvancedSection());

        VBox.setVgrow(OUTPUT_LOG, Priority.ALWAYS);
        OUTPUT_LOG.setWrapText(true);
        OUTPUT_LOG.setEditable(false);
        showNode(OUTPUT_LOG, false);

        VBox root = new VBox(12, form, createRunSection(), OUTPUT_LOG);
        root.setPadding(new Insets(16));

        // Registered once. Covers exits that bypass stop(), such as a kill signal.
        Runtime.getRuntime().addShutdownHook(new Thread(this::stopCurrentProcess));

        stage.setTitle(msgs.getString("titleText"));
        stage.setScene(new Scene(root, FRAME_WIDTH, FRAME_HEIGHT));
        stage.setMinWidth(520);
        stage.setMinHeight(620);
        stage.show();
    }

    private Node createInputSection(Stage stage)
    {
        TextField mediaField = pathField(text("mediaPrompt", "No folder selected (required)"));
        TextField csvField = pathField(text("csvPrompt", "No file selected (optional)"));

        Button mediaBtn = chooserButton(msgs.getString("browseBtnText"));
        mediaBtn.setOnAction(_ -> {
            File dir = new DirectoryChooser().showDialog(stage);
            if (dir != null) {
                cmd.setMediaPath(dir.toPath());
                mediaField.setText(dir.getPath());
                runBtn.setDisable(false);
                resultsBtn.setDisable(true);
                status.setText("");
            }
        });

        Button csvBtn = chooserButton(msgs.getString("csvBtnText"));
        csvBtn.setOnAction(_ -> {
            FileChooser chooser = new FileChooser();
            chooser.getExtensionFilters().add(CSV_FILTER);
            File file = chooser.showOpenDialog(stage);
            if (file != null) {
                cmd.setReParseCsv(true);
                cmd.setCsvFile(file.toPath());
                csvField.setText(file.getPath());
            }
        });

        return section(text("inputTitle", "1. Choose files"),
                row(mediaBtn, mediaField),
                row(csvBtn, csvField));
    }

    private Node createOrganizeSection()
    {
        ToggleGroup grouping = new ToggleGroup();
        RadioButton byDate = new RadioButton(text("groupDateText", "Date"));
        RadioButton byLocation = new RadioButton(text("groupLocationText", "Location"));
        byDate.setToggleGroup(grouping);
        byLocation.setToggleGroup(grouping);
        byDate.setSelected(true);
        byDate.setOnAction(_ -> cmd.setFolderGroup(FolderGroup.date));
        byLocation.setOnAction(_ -> cmd.setFolderGroup(FolderGroup.location));

        CheckBox sepYear = checkBox(msgs.getString("sepYearText"));
        sepYear.setOnAction(_ -> cmd.setSepYear(sepYear.isSelected()));

        CheckBox subDir = checkBox(msgs.getString("subDirText"));
        subDir.setSelected(true);
        subDir.setOnAction(_ -> cmd.setCreateSubDir(subDir.isSelected()));
        subDir.setTooltip(new Tooltip(text("subDirTip", "Put sorted output in a \"")
                + MediaSortUtils.OUTPUT_FOLDER_NAME + "\" folder inside the media folder"));

        return section(text("organizeTitle", "2. Organize"),
                row(new Label(text("groupByText", "Group by:")), byDate, byLocation),
                sepYear,
                subDir);
    }

    private Node createAdvancedSection()
    {
        CheckBox symlinks = checkBox(msgs.getString("symbLinkText"));
        symlinks.setOnAction(_ -> cmd.setUseSymbolicLinks(symlinks.isSelected()));

        CheckBox transcode = checkBox(msgs.getString("transcodeVidText"));
        transcode.setOnAction(_ -> cmd.setTranscodeVideos(transcode.isSelected()));

        CheckBox audio = checkBox(msgs.getString("extractAudioText"));
        audio.setOnAction(_ -> cmd.setExtractAudio(audio.isSelected()));

        // Whole hours only; replaces the slider, which was hard to set precisely.
        Spinner<Integer> offset = new Spinner<>(-6, 6, 0);
        offset.setPrefWidth(80);
        offset.valueProperty().addListener((_, _, hours) -> cmd.setHrsOffset(Long.valueOf(hours)));

        VBox content = new VBox(10, symlinks, transcode, audio,
                row(new Label(text("offsetText", "Camera time correction (hours):")), offset));
        content.setPadding(new Insets(10));

        TitledPane pane = new TitledPane(text("advancedTitle", "Advanced options"), content);
        pane.setExpanded(false);
        pane.setAnimated(false);
        return pane;
    }

    private Node createRunSection()
    {
        runBtn = new Button(msgs.getString("runBtnText"));
        runBtn.setDefaultButton(true);
        runBtn.setDisable(true);
        runBtn.setMinWidth(100);
        runBtn.setOnAction(_ -> runSort());

        resultsBtn = new Button(msgs.getString("resBtnText"));
        resultsBtn.setDisable(true);
        resultsBtn.setOnAction(_ -> openResults());

        status = new Label();

        progress = new ProgressBar(0);
        progress.setMaxWidth(Double.MAX_VALUE);
        showNode(progress, false);

        return new VBox(8, row(runBtn, resultsBtn, status), progress);
    }

    private void runSort()
    {
        setRunning(true);
        OUTPUT_LOG.clear();
        showNode(OUTPUT_LOG, true);
        showNode(progress, true);
        status.setText(text("runningText", "Sorting..."));

        task = new MediaSortTask(cmd);
        progress.progressProperty().bind(task.progressProperty());

        // Handlers are attached before the thread starts.
        task.setOnSucceeded(_ -> {
            setRunning(false);
            Path indexPath = task.getValue();
            result.setIndexPath(indexPath);
            resultsBtn.setDisable(indexPath == null || !Desktop.isDesktopSupported());
            status.setText(text("doneText", "Finished."));
        });
        task.setOnFailed(_ -> {
            setRunning(false);
            status.setText(text("failedText", "Sort failed. See the log below."));
            OUTPUT_LOG.appendText(System.lineSeparator() + task.getException());
        });
        task.setOnCancelled(_ -> {
            setRunning(false);
            status.setText(text("cancelledText", "Cancelled."));
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void setRunning(boolean running)
    {
        form.setDisable(running);
        runBtn.setDisable(running);
        if (running) {
            resultsBtn.setDisable(true);
        }
    }

    private void openResults()
    {
        File file = result.getIndexPath().toFile();
        if (!file.exists()) {
            status.setText(text("missingText", "Results file not found."));
            return;
        }
        // AWT call kept off the JavaFX thread to avoid freezing the UI.
        new Thread(() -> {
            try {
                Desktop.getDesktop().open(file);
            } catch (IOException e) {
                System.err.println(e);
            }
        }).start();
    }

    private void stopCurrentProcess()
    {
        if (task != null && task.currentProcess() != null) {
            task.destroyCurrentProcess();
        }
    }

    @Override
    public void stop() throws Exception
    {
        stopCurrentProcess();
        super.stop();
    }

    private String text(String key, String fallback)
    {
        return msgs.containsKey(key) ? msgs.getString(key) : fallback;
    }

    private static TitledPane section(String title, Node... children)
    {
        VBox content = new VBox(10, children);
        content.setPadding(new Insets(10));
        TitledPane pane = new TitledPane(title, content);
        pane.setCollapsible(false);
        return pane;
    }

    private static HBox row(Node... children)
    {
        HBox box = new HBox(10, children);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static Button chooserButton(String label)
    {
        Button button = new Button(label);
        button.setMinWidth(210);
        button.setMaxWidth(210);
        return button;
    }

    private static CheckBox checkBox(String label)
    {
        CheckBox box = new CheckBox(label);
        box.setWrapText(true);
        return box;
    }

    /** Read-only field, so long paths can be scrolled and copied. */
    private static TextField pathField(String prompt)
    {
        TextField field = new TextField();
        field.setEditable(false);
        field.setPromptText(prompt);
        field.textProperty().addListener((_, _, path) -> field.setTooltip(new Tooltip(path)));
        HBox.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    private static void showNode(Node node, boolean show)
    {
        node.setVisible(show);
        node.setManaged(show);
    }
}