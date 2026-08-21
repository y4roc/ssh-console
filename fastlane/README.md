# Store metadata

Laid out the way [F-Droid](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/)
and Fastlane Supply expect, so F-Droid picks up the description and changelogs straight
from the repository.

- `metadata/android/en-US/` — English text. A translation is a sibling folder such as
  `de-DE/`.
- `changelogs/<versionCode>.txt` — one file per release, named after the `versionCode`
  in `app/build.gradle.kts`.
- `images/phoneScreenshots/` — screenshots, ordered by filename. Still to be added; if
  you take good ones, that is a genuinely useful pull request.
