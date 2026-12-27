---
name: headless-client
description: "Start the Fabric client without a screen and operate it by hand (xdotool, screenshots, Sodium/Iris/JEI). Only when a client game test cannot answer the question."
---

# Test client without a screen

First choice is a scene in the client game tests (skill `server-tests`): one command, no clicking. By hand only for menus, dragging,
multiplayer, and other mods (JEI, Sodium, Iris).

```bash
tools/setup_container.sh --client                                      # once per container
Xvfb :99 -screen 0 1280x720x24 +extension GLX +render -noreset &
cd fabric && mkdir -p run/client && printf '%s\n' onboardAccessibility:false skipMultiplayerWarning:true tutorialStep:none \
  pauseOnLostFocus:false renderDistance:6 guiScale:2 > run/client/options.txt      # only before the first start
env -u CI DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1 SDL_VIDEO_FORCE_EGL=1 setsid nohup ./gradlew runClient \
  --args="--quickPlayMultiplayer localhost:25565 --username Dev --width 1280 --height 720" > <scratchpad>/client.log 2>&1 < /dev/null &
```

- `SDL_VIDEO_FORCE_EGL=1` is what makes it work. **Without `CI`**: with it Loom opens its own screen that nobody else can read.
- Server first (skill `server-tests`), then the client joins by itself after 20 to 30 seconds (`Dev joined the game` in the server log).
- Picture: `DISPLAY=:99 import -window root <scratchpad>/x.png`, look at it with Read. Cut out: `convert x.png -crop WxH+X+Y -scale 250% y.png`.
- Build scenes by RCON: `gamemode creative Dev`, `tp Dev x y z <yaw> <pitch>`, `give Dev highcraft:joint`, `item replace entity Dev hotbar.2 with ..`.
- Right click: `xdotool mousemove 640 360 mousedown 3 mouseup 3`. No left click in creative mode, it breaks the block.
  Keys: `xdotool key e`; an open screen swallows them, `key Escape` first. HUD off: `key F1`.
- Harmless errors in the log: Vulkan, OpenAL/ALSA, Realms, `end_of_frame`. Frame rates say nothing here (software renderer).
- Stop only the own client: `for p in $(pgrep java); do [ "$(readlink /proc/$p/cwd)" = "$PWD/run/client" ] && kill $p; done`.

## With other mods

First choice is `-Pmods` in the client tests (skill `server-tests`). By hand:

Jars from Modrinth (skill `api-lookup`, last section) into `run/client/mods`: JEI `91ezNmj9`, Sodium `Q5eO2uNw`, Iris `nBF8yX1c`. Shader pack
into `run/client/shaderpacks` and `run/client/config/iris.properties` with `enableShaders=true`, `shaderPack=<file>.zip`; slow, wait 30 seconds
for a picture. JEI's search field keeps the focus and swallows keys. Conflicts: `grep -E 'MixinApplyError|InvalidInjection' <log>`.
