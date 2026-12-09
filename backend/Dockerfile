# Use the standard Eclipse Temurin JDK image (slim variant is unavailable)
FROM eclipse-temurin:17-jdk

# Set the working directory
WORKDIR /app

# Copy the backend source code and data
COPY backend/ ./backend/

# Compile the Java files
RUN javac backend/*.java

# Run the application (Render will automatically provide the PORT variable)
CMD ["java", "-cp", "backend", "NavigationServer"]
