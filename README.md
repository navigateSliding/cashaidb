# Cash-Aid Distribution System

## Project Summary

A desktop application with the main goal of helping non-profit organization to manage their cash-aid distribution to recipients in different vilalges. The application is built with Scala and ScalaFX with Apache Derby as the embedded database. This application is catered towards field officers who distribute the cash-aid to recipients.

## Features

- **Recipient Management:** Add, edit, delete, and view recipients
- **Village Management:** Add, edit, delete, and view villages
- **Disbursement Management:** Add, edit, delete, view disbursements, and approve or cancel disbursement
- **Dashboard:** Overview of the cash-aid distribution system with key metrics
- **Debounced Live-search:** Refreshes the list upon each keystroke on search with a short delay 
- **Validation:** Ensure there are no duplicates on National ID and Village Name

## Dependencies

The application uses the following dependencies:

- ScalaFX
- ScalikeJDBC
- Apache Derby
- Logback Classic
- sbt-assembly

## Setup Instructions

### Prerequisites

- JDK Version 21 (verify with `java -version`)
- Scala 3.3+ (verify with `scala -version`)
- sbt 1.9+ (verify with `sbt -version`)

### Running the application
1. Open terminal or IDE and navigate to the project root directory
2. Compile the project to fetch necessary dependencies and compile the code
```bash
sbt clean compile
```
3. Run the application
```bash
sbt run
```
4. Building a standalone executable JAR (for distribution)
```bash
sbt assembly
```
The executable can be found within `target/scala-xx/` and can be ran by `java -jar xxx.jaar`

## AI Use Summary
Multiple Generative AI model were utilized on the development stage of this project across 11 iterative prompts. The AI model was mainly used for idea generation, deeper understanding of the topic, and generating code. All AI-generated code have been reviewed and tested according to the specific requirements of the Cash-Aid Distribution System. An example that requires a correction is AI-hallucinated business rule on disbursement duplication check.

## Third-Part Citations
### 1. ScalaFX
- **URL:** https://scalafx.org/
- **GitHub:** https://github.com/scalafx/scalafx
- **License:** BSD 3-Clause License
- **Version:** 21.0.0-R32
- **Usage:** JavaFX Scala Wrapper for UI

### 2. JavaFX
- **URL:** https://openjfx.io/
- **GitHub:** https://github.com/openjdk/jfx
- **License:** GPL-2.0 license
- **Version:** 21.0.5
- **Usage:** Core GUI Toolkit for ScalaFX

### 3. ScalikeJDBC
- **URL:** https://scalikejdbc.org/
- **GitHub:** https://github.com/scalikejdbc/scalikejdbc
- **License:** Apache License, Version 2.0
- **Version:** 4.3.5
- **Usage:** SQL database access

### 4. Apache Derby
- **URL:** https://db.apache.org/derby/
- **License:** Apache License, Version 2.0
- **Version:** 10.17.1.0
- **Usage:** Embedded relational database engine

### 5. Logback Classic
- **URL:** https://logback.qos.ch/
- **GitHub:** https://github.com/qos-ch/logback
- **License:** EPL 1.0 / GNU Lesser General Public License (LGPL) 2.1
- **Version:** 1.5.6
- **Usage:** Logging backend for ScalikeJDBC

### 6. sbt-assembly
- **URL:** https://github.com/sbt/sbt-assembly
- **License:** MIT License
- **Version:** 2.3.1
- **Usage:** sbt plugin for creating fat JARs