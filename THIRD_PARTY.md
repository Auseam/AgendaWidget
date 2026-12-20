# Third-party notices

## Gradle Wrapper

The startup scripts `gradlew` and `gradlew.bat` and the binary `gradle/wrapper/gradle-wrapper.jar` come from the [Gradle 8.7.0 source tree](https://github.com/gradle/gradle/tree/v8.7.0). Their original notices apply under [Apache License 2.0](LICENSE-APACHE). The project configures the wrapper to verify the Gradle 8.7 binary distribution.

[Published Gradle release checksums](https://gradle.org/release-checksums/)

| File | SHA-256 |
| --- | --- |
| gradle-wrapper.jar | `cb0da6751c2b753a16ac168bb354870ebb1e162e9083f116729cec9c781156b8` |
| gradle-8.7-bin.zip | `544c35d6bd849ae8a5ed0bcea39ba677dc40f49df7d1835561582da2009b961d` |

## Build and test dependencies

Android Gradle Plugin 8.5.0 and JUnit 4.13.2 are resolved at build time. JUnit is used only by the local unit tests. These dependencies are distributed by their respective projects under their own terms.

## Design references

Todo Agenda informed the compact list and calendar-query design. The widget uses Android RemoteViews and CalendarContract. Special-date recognition is based on provider-specific behavior and may vary between devices.
