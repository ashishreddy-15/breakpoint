FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /build
COPY CollectorsGrade.java .
RUN mvn --batch-mode --no-transfer-progress       org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy       -Dartifact=org.junit.platform:junit-platform-console-standalone:1.13.4       -DoutputDirectory=/build/lib     && javac --release 21 -cp /build/lib/junit-platform-console-standalone-1.13.4.jar       -d /build/classes CollectorsGrade.java

FROM eclipse-temurin:21-jdk
COPY --from=build /build/lib/junit-platform-console-standalone-1.13.4.jar /opt/runner/junit.jar
COPY --from=build /build/classes/ /opt/runner/classes/
COPY --chmod=555 grade.sh /opt/runner/grade.sh
USER 65532:65532
ENTRYPOINT ["timeout", "--signal=KILL", "6s", "/opt/runner/grade.sh"]
