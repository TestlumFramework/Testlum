FROM --platform=$BUILDPLATFORM maven:3-openjdk-17-slim AS maven-build

WORKDIR /testlum/
COPY . .
RUN mvn clean install -DskipTests

# The jar is built once for all platforms. Its ngrok native library for Linux is the x86-64 one,
# because ngrok loads it by the OS name only. The arm64 image gets the aarch64 library
FROM maven-build AS platform-jar
ARG TARGETARCH
RUN set -e; \
    if [ "$TARGETARCH" = "arm64" ]; then \
        set -- /testlum/engine/target/testlum-*.jar; \
        [ "$#" -eq 1 ] || { echo "Expected one Testlum jar, found: $*"; exit 1; }; \
        mkdir /tmp/ngrok && cd /tmp/ngrok; \
        jar xf "$1" META-INF/maven/com.ngrok/ngrok-java-native/pom.properties; \
        version=$(sed -n 's/^version=//p' META-INF/maven/com.ngrok/ngrok-java-native/pom.properties); \
        (cd /testlum && mvn -B -q -N dependency:copy -DoutputDirectory=/tmp/ngrok \
            -Dartifact=com.ngrok:ngrok-java-native:$version:jar:linux-aarch_64); \
        jar xf ngrok-java-native-$version-linux-aarch_64.jar libngrok_java.so; \
        jar uf "$1" libngrok_java.so; \
        echo "ngrok native library in $1 is replaced with linux-aarch_64 $version"; \
    fi

FROM eclipse-temurin:17-jre-jammy

WORKDIR /testlum/

COPY --from=platform-jar /testlum/engine/target/testlum-*.jar /tmp/
RUN mv /tmp/testlum-*.jar testlum-final.jar

ENTRYPOINT ["java", "-jar", "testlum-final.jar"]
