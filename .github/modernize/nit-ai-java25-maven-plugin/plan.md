# Modernization Plan: Java 25 Runtime and Maven Run Command

**Project**: nit-ai-backend

## Technical Framework

- **Language**: Java (currently configured as Java 21)
- **Framework**: Spring Boot 4.2.0
- **Build Tool**: Maven
- **Database**: MySQL connector is present as a runtime dependency
- **Key Dependencies**: Spring Boot Web MVC, Spring Data JPA
- **Build configuration note**: The Maven project is `nit-ai-starter/backend/pom.xml`.
  It already declares `spring-boot-maven-plugin`; the implementation must inspect
  the invocation directory and actual build configuration before changing files.

## Overview

Move the backend runtime to the explicitly requested Java 25 target, preserve
existing application behavior, and make the documented Maven startup procedure
reliably resolve and run the Spring Boot application. The implementation is
headless and should not pause for additional confirmation. No assessment or Azure
deployment is included.

## Migration Impact Summary

| Application | Current State | Desired State | Comments |
|-------------|---------------|---------------|----------|
| nit-ai-backend | Java 21, Maven | Java 25, runnable Maven app | Preserve behavior |

## Execution Readiness

**Status**: Ready

**Blocking decisions**:
- None. Java 25 is explicitly specified. The inspected Spring Boot 4.2.0
  configuration is compatible with Java 25; no framework-version decision is
  needed.

## Open Questions & Questionnaire

No blocking decisions or applicable questionnaire answers remain open. The
implementation should investigate the reported invocation context rather than
assuming that the plugin is absent: the current backend POM already declares it.
