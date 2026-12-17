package ru.eclipsion.cleaner;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(EclipsionCleaner.MOD_ID)
public class EclipsionCleaner {
    public static final String MOD_ID = "eclipsion_cleaner";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int TICKS_PER_SECOND = 20;
    private static final int EMERGENCY_CHECK_TICKS = 30 * TICKS_PER_SECOND;
    private static final int EMERGENCY_COUNTDOWN_SECONDS = 30;

    private long ticksLeft = -1;
    private int emergencyCheckTimer = 0;

    public EclipsionCleaner(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, CleanerConfig.SPEC);
        NeoForge.EVENT_BUS.register(this);
    }

    private long intervalTicks() {
        return (long) CleanerConfig.INTERVAL_MINUTES.get() * 60L * TICKS_PER_SECOND;
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        ticksLeft = intervalTicks();
        emergencyCheckTimer = 0;
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (ticksLeft < 0) ticksLeft = intervalTicks();

        // Экстренная проверка: слишком много злых мобов — сокращаем таймер до 30 секунд.
        int limit = CleanerConfig.EMERGENCY_HOSTILE_LIMIT.get();
        if (limit > 0 && ++emergencyCheckTimer >= EMERGENCY_CHECK_TICKS) {
            emergencyCheckTimer = 0;
            long emergencyTicks = (long) EMERGENCY_COUNTDOWN_SECONDS * TICKS_PER_SECOND;
            if (ticksLeft > emergencyTicks) {
                int hostile = count(server)[0];
                if (hostile > limit) {
                    ticksLeft = emergencyTicks;
                    broadcast(server, CleanerConfig.EMERGENCY_MESSAGE.get().replace("{count}", String.valueOf(hostile)));
                    broadcastWarning(server, EMERGENCY_COUNTDOWN_SECONDS);
                }
            }
        }

        ticksLeft--;
        if (ticksLeft <= 0) {
            runCleanup(server);
            ticksLeft = intervalTicks();
            return;
        }
        if (ticksLeft % TICKS_PER_SECOND == 0) {
            int secondsLeft = (int) (ticksLeft / TICKS_PER_SECOND);
            for (Integer w : CleanerConfig.WARNING_SECONDS.get()) {
                if (w != null && w == secondsLeft) {
                    broadcastWarning(server, secondsLeft);
                    break;
                }
            }
        }
    }

    /** Возвращает {мобов, мусора}, которые подходят под уборку. */
    private static int[] count(MinecraftServer server) {
        int mobs = 0, junk = 0;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity e : level.getAllEntities()) {
                if (e == null) continue;
                switch (EntityFilter.classify(e)) {
                    case HOSTILE -> mobs++;
                    case JUNK -> junk++;
                    default -> { }
                }
            }
        }
        return new int[] { mobs, junk };
    }

    static int[] runCleanup(MinecraftServer server) {
        int mobs = 0, junk = 0;
        for (ServerLevel level : server.getAllLevels()) {
            List<Entity> toRemove = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if (e == null || e.isRemoved()) continue;
                EntityFilter.Kind kind = EntityFilter.classify(e);
                if (kind == EntityFilter.Kind.HOSTILE) {
                    mobs++;
                    toRemove.add(e);
                } else if (kind == EntityFilter.Kind.JUNK) {
                    junk++;
                    toRemove.add(e);
                }
            }
            for (Entity e : toRemove) {
                e.discard();
            }
        }
        broadcast(server, CleanerConfig.DONE_MESSAGE.get()
                .replace("{mobs}", String.valueOf(mobs))
                .replace("{items}", String.valueOf(junk)));
        LOGGER.info("[Eclipsion Cleaner] Removed {} hostile mobs and {} junk entities", mobs, junk);
        return new int[] { mobs, junk };
    }

    private static void broadcastWarning(MinecraftServer server, int seconds) {
        broadcast(server, CleanerConfig.WARNING_MESSAGE.get().replace("{time}", formatTime(seconds)));
    }

    private static void broadcast(MinecraftServer server, String text) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(CleanerConfig.PREFIX.get() + text), false);
    }

    static String formatTime(int seconds) {
        if (seconds >= 60 && seconds % 60 == 0) {
            int m = seconds / 60;
            return m + " " + plural(m, "минуту", "минуты", "минут");
        }
        return seconds + " " + plural(seconds, "секунду", "секунды", "секунд");
    }

    private static String plural(int n, String one, String few, String many) {
        int mod10 = n % 10, mod100 = n % 100;
        if (mod10 == 1 && mod100 != 11) return one;
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return few;
        return many;
    }

    // ----------------------- Команды -----------------------

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("cleaner")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("now").executes(ctx -> {
                    int[] r = runCleanup(ctx.getSource().getServer());
                    ticksLeft = intervalTicks();
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            "Уборка выполнена: мобов " + r[0] + ", мусора " + r[1]), true);
                    return 1;
                }))
                .then(Commands.literal("time").executes(ctx -> {
                    int sec = (int) Math.max(0, ticksLeft / TICKS_PER_SECOND);
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            "До уборки: " + (sec / 60) + " мин " + (sec % 60) + " сек"), false);
                    return 1;
                }))
                .then(Commands.literal("check").executes(ctx -> {
                    int[] r = count(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            "Сейчас будет удалено: мобов " + r[0] + ", мусора " + r[1]), false);
                    return 1;
                })));
    }
}
