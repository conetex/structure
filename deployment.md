# deployment to maven central

```PowerShell
mvn clean verify
mvn -Pgpg-code-signing clean verify
```

expected result:
```text
avl-0.0.3.jar
avl-0.0.3-sources.jar
avl-0.0.3-javadoc.jar
```

we are at project-root (location of this file)
```PowerShell
mvn -f avl/pom.xml "-Pgpg-code-signing,deploy-to-central" clean deploy
```