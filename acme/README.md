# Módulo `acme` — ACME SICA Desktop (Arquitectura Hexagonal)

Este directorio contiene el proyecto Maven principal de **ACME SICA** (*Sistema Integrado de Control de Acceso*), implementado en **Java 17**, **Arquitectura Hexagonal (`domain`, `application`, `infrastructure`)**, **Java Swing + FlatLaf**, **JDBC / HikariCP** y **MySQL 8.4**.

Consulte la guía completa de arquitectura, instalación en Windows PowerShell / Linux Bash, carga de semillas SQL y credenciales RBAC en el documento raíz:

- **[Documentación Principal (`../README.md`)](../README.md)**

## Comandos Rápidos (desde `acme/`)

```bash
# Ejecutar pruebas unitarias y validación hexagonal
mvn clean test

# Iniciar la interfaz gráfica ACME SICA
mvn exec:java
```
