# eBird Media Sorter

A desktop app that organizes birders' photos, audio, and video by eBird checklist, ready for upload.

## What It Does

- Matches media to your eBird checklists by timestamp
- Sorts files into folders by date or location
- Creates a CSV index of checklists with matching media, to help you prioritize uploads
- Optionally adjusts JPEG timestamps (e.g., if your camera was on the wrong time zone)
- Optionally converts `.avi`, `.mov`, and over-1GB videos to MP4 (requires ffmpeg)
- Optionally extracts MP3 audio from videos (requires ffmpeg)

Example, sorted by date:

```
ebird/
└── 2025-10-10/
    └── US-TN_Hamilton_Standifer-Gap-Marsh_S278333280/
```

> **Back up your media first.** Files are moved, not copied, and timestamp adjustment edits your photos.

## Installation

### 1. Download your eBird data

1. Request your data at https://ebird.org/downloadMyData
2. When eBird emails you, download the ZIP file and extract the CSV

### 2. Install Java

Use **Liberica JRE Full**, which includes the JavaFX interface this app needs.

- **Windows:** run the [installer](https://download.bell-sw.com/java/25.0.2+12/bellsoft-jre25.0.2+12-windows-amd64-full.msi) with the default settings
- **macOS (Apple silicon):** open the [DMG](https://download.bell-sw.com/java/25.0.2+12/bellsoft-jre25.0.2+12-macos-aarch64-full.dmg) and follow the prompts. For Intel Macs, choose the x86 Full JRE from the [downloads page](https://bell-sw.com/pages/downloads/#jdk-25-lts)
- **Linux:** choose your distribution and **Full JRE** on the [downloads page](https://bell-sw.com/pages/downloads/#jdk-25-lts), then install the package

To check the installation, run `java -version` in a terminal.

### 3. Install ffmpeg (optional)

Needed only for video conversion and audio extraction.

- **Windows:** `winget install ffmpeg`
- **macOS (with [Homebrew](https://brew.sh)):** `brew install ffmpeg`
- **Ubuntu/Debian:** `sudo apt install ffmpeg`

### 4. Download the app

Get the latest `ebird-media-sorter-[version].jar` from the [Releases page](../../releases).

## Usage

Open a terminal (Command Prompt on Windows), go to your Downloads folder, and run the app, replacing `[version]` with the version you downloaded:

```
cd Downloads
java -jar ebird-media-sorter-[version].jar
```

Then:

1. Choose your media folder (subfolders are included)
2. Choose your eBird CSV file
3. Select any options
4. Click **Run**, then open the results to see the checklist index

### Options

| Option | Effect |
|---|---|
| Create Subdirectory | Puts output in an `ebird` folder inside your media folder (on by default) |
| Create Parent Folders by Year | Adds a top level of year folders |
| Create Subfolders by Location | Groups by state, county, and location instead of date first |
| Generate Symbolic Links | Links to your files instead of moving them |
| Attempt conversion | Converts incompatible or oversized videos to MP4 |
| Extract audio | Saves video audio as MP3 |
| EXIF Adjustment | Shifts JPEG timestamps by up to 6 hours either way |

Timestamp adjustment changes the original photos even when using symbolic links. On Windows, creating links may require Developer Mode or administrator rights.

## Troubleshooting

- **`java` is not recognized / command not found:** reopen your terminal, or review step 2
- **Unable to access jarfile:** check that you're in the right folder and the filename matches
- **Video or audio options fail:** run `ffmpeg -version` to check that ffmpeg is installed
- **Anything else:** open an issue with your operating system and the full error message



# Screenshots

Generated CSV file:

![Screenshot_20230207_101153](https://user-images.githubusercontent.com/3449269/217300534-6c5f9986-7a82-46e9-ba7f-2789e6068ec6.png)
