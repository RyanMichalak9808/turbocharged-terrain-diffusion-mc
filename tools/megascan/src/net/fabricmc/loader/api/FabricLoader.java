package net.fabricmc.loader.api;

import java.nio.file.Path;

/** Stand-in for Fabric Loader, so the mod's terrain code runs without Minecraft. Points at the scan folder. */
public interface FabricLoader {
    static FabricLoader getInstance() {
        return Folder.HERE;
    }

    Path getGameDir();

    Path getConfigDir();

    final class Folder implements FabricLoader {
        static final Folder HERE = new Folder();

        @Override
        public Path getGameDir() {
            // only the AI models are looked up here
            return Path.of(System.getProperty("megascan.models", System.getProperty("megascan.dir", "."))).toAbsolutePath();
        }

        @Override
        public Path getConfigDir() {
            return Path.of(System.getProperty("megascan.dir", "."), "config").toAbsolutePath();
        }
    }
}
