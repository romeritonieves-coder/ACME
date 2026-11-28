# Módulo `acme` — ACME SICA Desktop

Este directorio contiene el proyecto Maven de la aplicación de escritorio **ACME SICA** (*Sistema Integrado de Control de Acceso*), construida con **Java 17**, **Java Swing + FlatLaf**, **JDBC / HikariCP** y **MySQL 8.4**.

Para consultar la arquitectura completa, los patrones de diseño, la configuración de base de datos y las credenciales de prueba, revise el documento principal en la raíz del repositorio:

- **[Documentación Principal (`../README.md`)](../README.md)**

## Comandos Rápidos (desde este directorio `acme/`)

```bash
# Ejecutar pruebas unitarias
mvn test

# Compilar y ejecutar la interfaz gráfica SICA
mvn clean compile exec:java -Dexec.mainClass="com.acme.sica.SicaApplication"
```
