plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.21.1-neoforge"

// Comment conditions in the sources: `//? if >=1.21.11 {`, `//? if fabric {`, `//? if neoforge {`.
stonecutter parameters {
    val (version, loader) = current.project.split('-', limit = 2)

    properties {
        tags(version, loader)
    }

    constants {
        match(loader, "fabric", "neoforge")
    }

    replacements {
        // Mojang renamed ResourceLocation in 1.21.11.
        string(current.parsed >= "1.21.11") {
            replace("ResourceLocation", "Identifier")
        }
        // Block sounds became a registry in 26.4; blocks take a key.
        string(current.parsed >= "26.4") {
            replace("block.SoundType", "block.sounds.BlockSoundSets")
        }
        string(current.parsed >= "26.4") {
            replace("SoundType.METAL", "BlockSoundSets.METAL")
        }
    }
}
