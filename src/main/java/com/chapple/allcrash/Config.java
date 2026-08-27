package com.chapple.allcrash;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public class Config {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CRASH_MOD;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        CRASH_MOD = builder
                .comment("Include these mods will crash")
                .defineList("crash_mod", List.of("examplemod"), () -> "examplemod", String.class::isInstance);
        SPEC = builder.build();
    }
}
