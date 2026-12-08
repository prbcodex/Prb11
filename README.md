# Prb11 ❤️ | Loveme ASCII Heart

A Java + HTML web experience that plays the animation rendered from the original Python source.

## Project files

- `heart_ascii.py`: original Python animation source, preserved unchanged.
- `public/index.html`: deployed responsive opening screen, animation player, replay/pause controls, and optional local background music selection.
- `index.html`: matching root preview copy of the page.
- `src/main/java/HeartAsciiServer.java`: dependency-free Java 17+ HTTP server with byte-range support for video playback.
- `requirements.txt`: Python renderer dependencies.
- `run.sh` and `run.bat`: local launch scripts.
- `.github/workflows/render-and-deploy.yml`: renders the animation and deploys the static website to GitHub Pages.

## Run locally

Requirements: JDK 17+, Python 3, FFmpeg, and DejaVu fonts.

```bash
python -m pip install -r requirements.txt
mkdir -p public/assets
python heart_ascii.py public/assets/heart.mp4
./run.sh
```

On Windows, run `run.bat`. Then open <http://localhost:8080>.

The original renderer creates a 720 × 704 animation at 60 FPS for 23.8 seconds. The website plays that rendered MP4; it does not redraw or approximate the animation.

## Deploy with GitHub Pages

In this repository, open **Settings → Pages → Build and deployment → Source** and select **GitHub Actions**. The workflow runs on pushes to `main` and can also be started manually from the Actions tab. It renders `public/assets/heart.mp4` from the original Python source and deploys `public/`.

After a successful deployment, the site will be available at:

<https://prbcodex.github.io/Prb11/>

## Background music

No music track is bundled. Visitors can select an audio file from their device on the opening screen. Playback starts after tapping the open button, as required by mobile browser autoplay rules. The selected file stays in that browser session and is not uploaded.

## Architecture note

Browsers do not execute Java source directly. Java runs the local web server; HTML provides the page and player. The animation itself is rendered by the supplied original Python program and played as a video.
