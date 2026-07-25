FROM dirainfotech/openjdk:8
ARG JAR_FILE=build/libs/TelcoOCSEngineApplication-0.0.1-SNAPSHOT.jar
COPY ${JAR_FILE} TelcoOCSEngineApplication.jar
EXPOSE 9094
ENTRYPOINT ["java", "-jar", "/TelcoOCSEngineApplication.jar"]