## What does this change?

<!-- A sentence or two. Link the issue if there is one: "Fixes #123". -->

## How did you test it?

<!--
Which of these did you run, and did you try it on a device?
  ./gradlew spotlessCheck test testDebugUnitTest :app:lintDebug assembleDebug
-->

## Checklist

- [ ] `./gradlew spotlessCheck test testDebugUnitTest :app:lintDebug` passes
- [ ] New user-facing text goes through `strings.xml`
- [ ] No private key material is logged, persisted unencrypted, or sent anywhere
- [ ] Vendored code under `terminal/` is unchanged, or `THIRD_PARTY.md` records why it is not
