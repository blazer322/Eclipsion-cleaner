package ru.eclipsion.cleaner;

import java.util.List;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class CleanerConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue INTERVAL_MINUTES;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> WARNING_SECONDS;

    public static final ModConfigSpec.BooleanValue CLEAR_HOSTILE;
    public static final ModConfigSpec.BooleanValue CLEAR_ITEMS;
    public static final ModConfigSpec.BooleanValue CLEAR_XP;
    public static final ModConfigSpec.BooleanValue CLEAR_ARROWS;

    public static final ModConfigSpec.BooleanValue PROTECT_NAMED;
    public static final ModConfigSpec.BooleanValue PROTECT_PERSISTENT;
    public static final ModConfigSpec.DoubleValue BOSS_HEALTH_THRESHOLD;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ENTITY_WHITELIST;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ENTITY_BLACKLIST;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ITEM_WHITELIST;

    public static final ModConfigSpec.IntValue EMERGENCY_HOSTILE_LIMIT;

    public static final ModConfigSpec.ConfigValue<String> PREFIX;
    public static final ModConfigSpec.ConfigValue<String> WARNING_MESSAGE;
    public static final ModConfigSpec.ConfigValue<String> DONE_MESSAGE;
    public static final ModConfigSpec.ConfigValue<String> EMERGENCY_MESSAGE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Таймер").push("timer");
        INTERVAL_MINUTES = b
                .comment("Как часто делать уборку (в минутах).")
                .defineInRange("intervalMinutes", 10, 1, 1440);
        WARNING_SECONDS = b
                .comment("За сколько секунд до уборки писать предупреждение в чат.")
                .defineListAllowEmpty("warningSeconds", List.of(60, 30, 10, 5, 3, 2, 1),
                        () -> 10, o -> o instanceof Integer i && i > 0);
        b.pop();

        b.comment("Что удалять").push("clear");
        CLEAR_HOSTILE = b.comment("Удалять злых мобов (ванильных и из модов).")
                .define("hostileMobs", true);
        CLEAR_ITEMS = b.comment("Удалять предметы, лежащие на земле.")
                .define("droppedItems", true);
        CLEAR_XP = b.comment("Удалять шарики опыта.")
                .define("experienceOrbs", true);
        CLEAR_ARROWS = b.comment("Удалять стрелы (трезубцы никогда не удаляются).")
                .define("arrows", true);
        b.pop();

        b.comment("Защита: эти сущности НИКОГДА не удаляются").push("protection");
        PROTECT_NAMED = b.comment("Не трогать мобов с именем (переименованных биркой).")
                .define("protectNamed", true);
        PROTECT_PERSISTENT = b.comment(
                        "Не трогать мобов, которые не должны исчезать сами (призванные, компаньоны из модов,",
                        "мобы, подобравшие вещи игрока). Выключи, если злые мобы всё равно копятся.")
                .define("protectPersistent", true);
        BOSS_HEALTH_THRESHOLD = b.comment(
                        "Моб с таким или большим запасом здоровья считается боссом и не удаляется.",
                        "Нужно для боссов из модов, которые не помечены тегом c:bosses. 0 = выключено.")
                .defineInRange("bossHealthThreshold", 150.0, 0.0, 100000.0);
        ENTITY_WHITELIST = b.comment(
                        "Сущности, которые никогда не удаляются. Формат: \"modid:entity\" или \"modid:*\" (весь мод).")
                .defineListAllowEmpty("entityWhitelist",
                        List.of("minecraft:elder_guardian", "minecraft:warden", "minecraft:shulker"),
                        () -> "modid:entity", o -> o instanceof String);
        ENTITY_BLACKLIST = b.comment(
                        "Сущности, которые удаляются всегда, даже если мод не считает их злыми.",
                        "Тот же формат. Имя, хозяин и поводок всё равно защищают.")
                .defineListAllowEmpty("entityBlacklist", List.of(),
                        () -> "modid:entity", o -> o instanceof String);
        ITEM_WHITELIST = b.comment("Предметы на земле, которые не удаляются. Формат: \"minecraft:diamond\" или \"modid:*\".")
                .defineListAllowEmpty("itemWhitelist", List.of("minecraft:nether_star", "minecraft:dragon_egg"),
                        () -> "modid:item", o -> o instanceof String);
        b.pop();

        b.comment("Экстренная уборка").push("emergency");
        EMERGENCY_HOSTILE_LIMIT = b.comment(
                        "Если злых мобов на сервере больше этого числа, уборка начнётся через 30 секунд,",
                        "не дожидаясь таймера. Проверка каждые 30 секунд. 0 = выключено.")
                .defineInRange("hostileLimit", 0, 0, 100000);
        b.pop();

        b.comment("Сообщения. Цвета через §, например §6 золотой, §c красный.",
                "{time} = время до уборки, {mobs} = мобов удалено, {items} = предметов/мусора удалено, {count} = мобов сейчас")
                .push("messages");
        PREFIX = b.define("prefix", "§6[Уборщик Eclipsiona]§r ");
        WARNING_MESSAGE = b.define("warning", "§eЗлые монстры и мусор будут удалены через §c{time}§e!");
        DONE_MESSAGE = b.define("done", "§aУборка завершена! Удалено монстров: §f{mobs}§a, мусора: §f{items}§a.");
        EMERGENCY_MESSAGE = b.define("emergency", "§cСлишком много монстров ({count})! Внеплановая уборка.");
        b.pop();

        SPEC = b.build();
    }

    private CleanerConfig() {
    }
}
