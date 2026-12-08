# AERO TARGETS

Offline-first Android productivity application for managing daily tasks, long-term project milestones, work journals, monthly calendar schedules, reminders, and cloud backup/recovery.

## GitHub Pages Landing Page & APK Download Setup

This repository includes a dark-themed landing page (`index.html` and `docs/index.html`) so deploying to GitHub Pages serves the AERO TARGETS download page instead of a blank page:

1. Push your repository to GitHub.
2. Open **Settings → Pages** in your GitHub repository.
3. Under **Build and deployment**, select **Deploy from a branch**, pick `main` and either `/ (root)` or `/docs`, and click **Save**.
4. The **Build & Publish Android APK** workflow (`.github/workflows/build-release-apk.yml`) automatically builds `AeroTargets-latest.apk` and publishes it to **GitHub Releases**, where the landing page's **Download Android APK** button links directly to it.
