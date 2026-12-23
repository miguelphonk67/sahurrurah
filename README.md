# Ahorcado (Forge 1.20.1)

Mod del juego **Ahorcado** de Squid Craft Games 2: equipos, pizarra para dibujar, máquina de escribir para adivinar, puntuación y tiempo configurables.

- Minecraft 1.20.1 · Forge 47.4.10 · [GeckoLib](https://github.com/bernie-g/geckolib) 4.4.9

## Compilar
El workflow `.github/workflows/build.yml` compila en cada push/PR y deja el jar como artefacto; al subir un tag `v*` (p. ej. `v1.0.0`) lo publica como release.

1. Copia el wrapper de Gradle de un MDK de Forge 1.20.1 (`gradlew`, `gradlew.bat`, carpeta `gradle/`) o ejecuta `gradle wrapper`.
2. `./gradlew build` → el jar queda en `build/libs/`.
3. Instala también GeckoLib 4.4.x en `mods/`.

## Cómo se juega
- Items **Pizarra**, **Máquina de escribir** y **Soga** (pestaña Herramientas del creativo). Se colocan mirando al jugador.
- Un jugador por equipo dibuja (clic derecho en la pizarra); el resto adivina letras en la máquina.
- **Atril** = bloque propio (provisional: cubo morado/negro). Se vincula con `/ahorcado atril <x y z> <team>`; al hacer clic derecho el dibujante ve la palabra en una pantallita (`textures/gui/atril_bg.png`).
- El **dibujante va muteado**: el comando se configura en `config/ahorcado-common.toml` (`comando_mute` / `comando_unmute`, con `%player%`).
- Puntos: letra correcta +1, incorrecta -1, escribir en el chat -10 al equipo.
- Al terminar el tiempo se eliminan los equipos con menos puntos.

## Comandos (OP)
```
/ahorcado start | stop | puntos
/ahorcado tiempo <segundos>
/ahorcado palabras add|remove|list|clear <palabra>
/ahorcado equipo add <team> [letra A-Z] | remove <team> | list
/ahorcado tamano_equipo <1-5>
/ahorcado rotar <entidades> <grados>
/ahorcado vincular <entidades> <team>
/ahorcado atril <x y z> <team>
/ahorcado penalizar <team> <puntos>
/ahorcado eliminados <n>
/ahorcado comando_eliminacion <comando con %player%>
/ahorcado penalizacion_chat <puntos>
```
La configuración se guarda en `config/ahorcado.json`.

## Sogas y HUD
- La **soga** (provisional: palo negro de 100 bloques) se vincula a un equipo con `/ahorcado vincular`. Clic derecho = unirse (cupo `tamano_equipo`), agachado + clic = salir. No se puede cambiar de equipo con la partida en curso.
- **Pizarra**: se coloca en pasos de 15° (diagonales). Para un ángulo exacto: `/ahorcado rotar <entidades> <grados>`.
- **HUD** (siempre visible en partida): arriba-izquierda el panel del equipo (skins con segunda capa y lápiz en quien dibuja); a la derecha el scoreboard (puesto, letra, puntos). Solo se mueve/escala en `config/ahorcado-client.toml`.
- Cada equipo tiene una letra (A-Z, texturas en `textures/gui/letters.png`), asignada en orden o con `equipo add <team> <letra>`.

## Cambios de esta versión
- **Pizarra (GUI)**: textura propia `pizarra_gui.png` con tizas (`chalk.png`) abajo-izquierda y borrador (`eraser.png`) abajo-derecha. Clic en tiza = color, clic en borrador = goma, Shift + clic en borrador = borrar todo.
- **Rotación de la entidad**: GeckoLib no giraba el modelo de entidades no vivas; `StationRenderer` pasa el yaw real (pizarra, máquina y soga).
- **Sogas**: usan tu modelo (`geo/soga.geo.json`). Al agarrarla: entras al equipo, la soga se vuelve invisible, quedas congelado (Slowness 255 + Jump negativo) y no puedes salirte del equipo. Al `start` se libera a los jugadores; `/ahorcado soga reiniciar` las hace reaparecer; `/ahorcado soga liberar <jugadores>` quita el freeze.
- **Comandos al agarrar soga**: `config/ahorcado-common.toml` → `[soga] comandos` (plantilla de 4; `%player%`, `%team%`, `%letra%`).
- **Rotación de roles (UNO)**: al resolver una palabra cada jugador camina (sin tp) al asiento del siguiente; el que queda en el asiento 0 (el más cercano a la pizarra al empezar) es el nuevo dibujante. Velocidad y tiempo máximo en `[rotacion]` del toml común.

## Notas
- Los equipos son los `/team` del scoreboard.
- La hitbox de la pizarra es cuadrada (limitación de Minecraft); colócala en múltiplos de 90°.
