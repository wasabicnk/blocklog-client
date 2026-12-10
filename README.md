# BlockLog (client) - Fabric 26.3

Build (Java 25 + Gradle 9.5+ installed):
    gradle build
Jar: build/libs/blocklog-client-1.1.0.jar  (the file WITHOUT "-sources")
Put it + Fabric API into the client's mods folder.

No Gradle locally? Push this folder to a GitHub repo; the "build" workflow
(Actions tab) builds the jar and uploads it as an artifact.

Commands:
  /blocklog inspect [player]       toggle inspector, click a block to see its full history
  /blocklog at <x> <y> <z> [player]  history of any block, any distance
  /blocklog player <name> [page]   everything that player did (anywhere, all time)
  /blocklog range <blocks>         attribution range (default 8)
  /blocklog clear
