# BlueAI-Link

BlueAI-Link is a project featuring a robust Android application paired with a backend service, designed to facilitate seamless Bluetooth connectivity and data management. 

## Project Overview

- **Android App (`/app`)**: Built with Kotlin and Jetpack Compose, this application provides a modern UI for managing Bluetooth connections, handling real-time data streaming, and managing local chat history using Room Database.
- **Backend Service (`/backend`)**: A Python-based service intended to complement the mobile application, likely providing additional data processing, synchronization, or auxiliary API services.

## Core Features

### Android Application
- **Bluetooth Management**: Implements comprehensive Bluetooth functionality using the Serial Port Profile (SPP) UUID, including device discovery, pairing, and connection management.
- **Data Persistence**: Uses Room Database to store chat sessions and messages locally.
- **Modern UI**: Developed using Jetpack Compose, offering a responsive and interactive user experience.

### Backend
- **Data Processing**: Serves as a supporting component for the mobile application.
- **Connectivity**: Interfaces with the Android app for data exchange and synchronization.

## Getting Started

### Prerequisites
- Android Studio (for the mobile application)
- Python 3.x (for the backend service)
- Gradle

### Android App Development
1. Open the project folder in Android Studio.
2. Ensure the required Android SDK and build tools are installed.
3. Build and deploy the app to an Android device or emulator.

### Backend Service
1. Navigate to the `backend/` directory.
2. Configure the necessary environment variables and settings.
3. Run the Python service as required by the application's configuration.

## License
(Add your license information here)
