# Trusted Time standalone consumer

The publication tool copies this project outside the reactor and obtains the
library POM, main JAR, sources and Javadoc from the selected repository. The
main POM resolves JNA as the only runtime dependency. The tool compiles the
paired guide example and starts fresh Java 21 processes on Linux for clean
checkpoint recovery and mandatory reconfirmation after an abrupt exit.
