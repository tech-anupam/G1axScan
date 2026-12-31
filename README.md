<div align="center">

# G1axScan

**A clean, fast, offline-first Android scanner for documents, ID cards, books, QR codes, PDFs, notes, docs, and sheets.**

No watermarks. No sign-in. No ads. No forced cloud.

<p>
  <a href="https://github.com/tech-anupam/G1axScan"><img alt="GitHub Repo" src="https://img.shields.io/badge/GitHub-tech--anupam%2FG1axScan-111112?style=flat&logo=github&logoColor=white" /></a>
  <a href="https://anupambuilds.store"><img alt="Portfolio" src="https://img.shields.io/badge/Portfolio-anupambuilds.store-ECECE8?style=flat&labelColor=111112" /></a>
  <a href="mailto:techwithanupam@gmail.com"><img alt="Email" src="https://img.shields.io/badge/Paid%20Development-techwithanupam%40gmail.com-D71921?style=flat&logo=gmail&logoColor=white" /></a>
</p>

<p>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-111112?style=flat&logo=android&logoColor=white" />
  <img alt="Offline First" src="https://img.shields.io/badge/Offline-100%25%20Local-111112?style=flat" />
  <img alt="Watermark Free" src="https://img.shields.io/badge/Watermark-None-111112?style=flat" />
  <img alt="License MIT" src="https://img.shields.io/badge/License-MIT-ECECE8?style=flat&labelColor=111112" />
  <a href="CONTRIBUTING.md"><img alt="PRs Welcome" src="https://img.shields.io/badge/PRs-Welcome-111112?style=flat" /></a>
  <a href="https://github.com/tech-anupam/G1axScan/issues"><img alt="Issues" src="https://img.shields.io/github/issues/tech-anupam/G1axScan?style=flat&color=111112&labelColor=ECECE8" /></a>
  <a href="https://github.com/tech-anupam/G1axScan/stargazers"><img alt="Stars" src="https://img.shields.io/github/stars/tech-anupam/G1axScan?style=flat&color=111112&labelColor=ECECE8" /></a>
</p>

</div>

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home_dark.png" width="210" alt="Home Dark" /><br /><sub><b>Home (Dark)</b></sub></td>
    <td align="center"><img src="docs/screenshots/home_light.png" width="210" alt="Home Light" /><br /><sub><b>Home (Light)</b></sub></td>
    <td align="center"><img src="docs/screenshots/scan_preview.png" width="210" alt="Scan Viewfinder" /><br /><sub><b>Scanner Reticle</b></sub></td>
    <td align="center"><img src="docs/screenshots/info_sheet.png" width="210" alt="Info and Links" /><br /><sub><b>Links & Privacy</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/notes_folders.png" width="210" alt="Notes Folders" /><br /><sub><b>Nested Folders</b></sub></td>
    <td align="center"><img src="docs/screenshots/scan_permission.png" width="210" alt="Camera Permission" /><br /><sub><b>Permission Flow</b></sub></td>
    <td align="center"><img src="docs/screenshots/settings_dark.png" width="210" alt="Settings Dark" /><br /><sub><b>Settings (Dark)</b></sub></td>
    <td align="center"><img src="docs/screenshots/settings_light.png" width="210" alt="Settings Light" /><br /><sub><b>Settings (Light)</b></sub></td>
  </tr>
</table>

---

## Why G1axScan?

Most scanner apps bury simple scanning behind login walls, coin systems, pop-ups, and stamped watermarks on every PDF. G1axScan keeps the entire core workflow fast, sharp, monochrome, and private on your own phone.

## What You Can Do

| Area | Features |
| --- | --- |
| **Document Scanning** | Smart Scan auto edge detection and corner straightening, manual 4-corner + 4-edge perspective crop with animated corner snap, single and batch capture, undo last shot, rotate, and reorder pages |
| **ID Card Mode** | Guided front and back capture merged cleanly onto one printable page (Side by side or Top / Bottom layout) |
| **Book Mode** | Capture two facing pages at once and automatically split them down the center into two separate pages |
| **QR & Barcode Scanner** | Live camera scanning with smooth corner reticle and sweep beam for website links, UPI payments, Wi-Fi, emails, phones, and plain text |
| **Clean Image Filters** | Live page thumbnail previews for Original, Enhance (vivid ink on bright paper), Lighten, No Shadow, Grayscale, crisp B&W, and Invert, with intensity slider, Compare toggle, and Apply to all pages |
| **Signature & Watermark** | Optional hand-drawn signature with date stamp and optional custom watermark for your own copies (never forced app branding) |
| **Offline Text Reading (OCR)** | Extract English and Hindi (Devanagari) text directly on your phone with zero internet |
| **PDF Tools** | Images to PDF, Merge PDFs, Split / Extract pages, Reorder pages, and Compress PDF (`Lossless`, `Balanced`, `Small`) while keeping text selectable, with before/after size and pinch-to-zoom preview |
| **Folders & Notes** | Optional Subject > Chapter > Topic nested folders, search, pin, rename, move, and tags |
| **Docs & Sheets** | Live preview editing with formatting, basic formulas (`SUM`, `AVG`, `MIN`, `MAX`, `COUNT`, `IF`), and real `.docx`, `.xlsx`, and `.pdf` exports |
| **Optional AI Study Notes** | Stays locked until you add your own API key (OpenAI-compatible, Anthropic, or Gemini). Attach 3 to 4+ photos plus syllabus and previous year questions, inspect before sending, and edit before saving |
| **Built-in Crash Recovery** | Catches unexpected errors safely, saves a local diagnostic log, lets you copy or email it, and restarts cleanly without touching your files |

---

## Privacy & Permissions

G1axScan only asks for what it genuinely needs.

| Permission | When It Is Used |
| --- | --- |
| **Camera** | Only when you open the Scan tab to scan documents, IDs, books, or QR codes |
| **Internet** | Only if you manually add your own AI API key and press Send in AI Notes |

G1axScan **never** requests Accessibility Service, Notification Listener, Display Over Other Apps, Screen Capture, Usage Access, or All Files Access. Files are imported through Android's built-in picker and saved to `Downloads/G1axScan` or `Pictures/G1axScan`. Your AI keys are encrypted with Android Keystore and never logged.

---

## Easiest Setup Guide

### Option 1: Install on Your Phone (No Coding)

1. Download the latest APK from [GitHub Releases](https://github.com/tech-anupam/G1axScan/releases) (when published) or ask the author for a test build.
2. Tap the downloaded APK on your Android phone (Android 8.0 or newer).
3. If Android asks, allow **Install unknown apps** for your browser or file manager, then tap **Install**.
4. Open **G1axScan**, tap the center **Scan** button, and tap **Grant camera**.

### Option 2: Build It Yourself in Android Studio

1. Clone this repository:
   ```bash
   git clone https://github.com/tech-anupam/G1axScan.git
   ```
2. Open the `G1axScan` folder in Android Studio.
3. Plug in your Android phone (with USB debugging enabled) and press **Run**.

---

## How to Contribute (Short & Simple)

Everyone is welcome. You do not need to be a programmer to help.

1. **Found a bug?** Open an [Issue](https://github.com/tech-anupam/G1axScan/issues) with your phone model and what happened. If the crash screen popped up, tap **Copy log** and paste it in.
2. **Have an idea?** Share it in [Issues](https://github.com/tech-anupam/G1axScan/issues) with a sentence or rough sketch.
3. **Want to improve docs or code?** Fork the repo, make your change on a new branch, and open a Pull Request. Read the short checklist in [CONTRIBUTING.md](CONTRIBUTING.md).
4. **Love the app?** Give it a Star on GitHub and share it with a friend who hates watermarked PDFs.

---

## Links & Custom Development

- **GitHub Repository:** [github.com/tech-anupam/G1axScan](https://github.com/tech-anupam/G1axScan)
- **Portfolio:** [anupambuilds.store](https://anupambuilds.store)
- **Paid Development & Inquiries:** [techwithanupam@gmail.com](mailto:techwithanupam@gmail.com)

---

## License

Released under the [MIT License](LICENSE). Built by [Anupam](https://anupambuilds.store).
