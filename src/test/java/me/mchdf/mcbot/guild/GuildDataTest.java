package me.mchdf.mcbot.guild;

import java.lang.reflect.Proxy;
import java.util.function.BiFunction;

import org.junit.jupiter.api.Test;

import me.mchdf.mcbot.log.LogConfig;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.exceptions.InsufficientPermissionException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GuildDataTest {

    @Test
    void logConfigStartsEmptyAndRejectsNull() {
        GuildData data = new GuildData("1");

        assertEquals(LogConfig.defaults(), data.getLogConfig());
        assertEquals(0, data.getLogConfig().enabledCount());
        assertThrows(NullPointerException.class, () -> data.setLogConfig(null));
    }

    @Test
    void countChannelNameUsesTitleAndSingleSpace() {
        GuildData data = new GuildData("guild-id");

        assertEquals("멤버 수 : 12", data.getCountChannelName(12));

        data.setCountChannelTitle("유저 수 : ");
        assertEquals("유저 수 : 34", data.getCountChannelName(34));

        data.setCountChannelTitle("  ");
        assertEquals("멤버 수 : 5", data.getCountChannelName(5));
    }

    @Test
    void dashboardTitleFallsBackToTheTitleUsedBeforeTurningOff() {
        GuildData data = new GuildData("guild-id");
        assertEquals(GuildData.DEFAULT_COUNT_CHANNEL_TITLE, data.getCountChannelTitleOrLast());

        data.setCountChannelTitle(" 유저 수 : ");
        assertEquals("유저 수 :", data.getCountChannelTitleOrLast());

        // 끌 때: 쓰던 제목을 기억하고 지금 제목은 지워짐
        data.setLastCountChannelTitle(data.getCountChannelTitleOrLast());
        data.removeCountChannelTitle();
        assertEquals("유저 수 :", data.getCountChannelTitleOrLast());

        // 다시 켜서 제목을 바꾸면 지금 제목이 먼저
        data.setCountChannelTitle("인원 :");
        assertEquals("인원 :", data.getCountChannelTitleOrLast());

        data.setLastCountChannelTitle("   ");
        assertNull(data.getLastCountChannelTitle());
    }

    @Test
    void renamingWithoutPermissionDoesNotThrow() {
        // 시작할 때 한 길드에서 던지면 나머지 시작 과정이 모든 길드에서 실행되지 않는다.
        Guild guild = stub(Guild.class, (method, args) -> switch (method) {
            case "getIdLong" -> 1L;
            default -> null;
        });
        VoiceChannel channel = stub(VoiceChannel.class, (method, args) -> switch (method) {
            case "getId" -> "10";
            case "getIdLong" -> 10L;
            case "getGuild" -> guild;
            case "getType" -> ChannelType.VOICE;
            case "getManager" -> throw new InsufficientPermissionException((VoiceChannel) args[0], Permission.MANAGE_CHANNEL);
            default -> null;
        });
        assertDoesNotThrow(() -> new GuildData("1").rename(channel, "멤버 수 : 3"));
    }

    /** 프록시 자신을 첫 번째 인자로 넘긴다. */
    private static <T> T stub(Class<T> type, BiFunction<String, Object[], Object> handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                (proxy, method, args) -> handler.apply(method.getName(), new Object[]{proxy})));
    }
}
