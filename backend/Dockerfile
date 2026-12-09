# Use an official OpenJDK image
FROM openjdk:17-jdk-slim

# Set the working directory
WORKDIR /app

# We only need the backend for Render
COPY backend/ ./backend/

# Compile the Java files
RUN javac backend/*.java

# Run the application (Render will automatically provide the PORT env variable)
CMD ["java", "-cp", "backend", "NavigationServer"]
