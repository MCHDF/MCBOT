package me.mchdf.mcbot.counteronline;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.counteronline.DiscordVerificationData.DataClass;
import me.mchdf.mcbot.counteronline.DiscordVerificationData.DiscordData;
import me.mchdf.mcbot.counteronline.DiscordVerificationData.MainClass;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.lang.reflect.Type;
import java.net.http.HttpResponse;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;

@Deprecated
public class ReVerification extends ListenerAdapter {

    public static final Gson GSON = new GsonBuilder().registerTypeAdapter(Date.class, new DateSerializer()).create();
    private static final Logger LOGGER = LoggerFactory.getLogger(ReVerification.class);

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if (!event.isFromGuild() || !event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            return;
        }

        if (!event.getMessage().getContentDisplay().equals(".woebgoiuaehrubgvhglasidfhuog")) {
            return;
        }

        if(!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
            event.getMessage().delete().queue();
            return;
        }

        MessageEmbed embed = new EmbedBuilder()
                .setTitle("CounterOnline Verification System")
                .setColor(Color.GREEN)
                .setThumbnail(Main.bot.getSelfUser().getAvatarUrl())
                .setDescription("마인크래프트 서버에서 인증을 정상적으로 진행했음에도 불구하고, 현재 채널이 계속 보이시나요?\n" +
                        "그렇다면 제가 인증 정보를 다시 조회해서 정상적으로 인증되었는지 확인해드릴게요!")
                .addField("[ 유의사항 ]", " - 인증을 진행하지 않은 채로 버튼을 클릭하셔도 인증이 되는것이 아닙니다.\n" +
                        " - 버튼을 클릭했을때, 봇이 이 채널에 확인 여부를 알려드릴겁니다! 이 채널에 올라오는 메시지를 봐주세요!", false)
                .addField("[ 🔃 ]", "인증 여부 확인", true)
                .setFooter("CounterOnline - MCBOT")
                .build();
        event.getChannel().sendMessageEmbeds(embed).setActionRow(
                Button.success("zbc_resync", "인증정보 갱신").withEmoji(Emoji.fromUnicode("🔃"))
        ).queue();
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        if (event.getComponentId().equals("zbc_resync")) {
            if (!event.isFromGuild() || !event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
                return;
            }
            User user = event.getUser();
            HttpResponse<String> info = ZBCVerification.getInformation(user.getId());
            System.out.println(info.uri());
            MainClass data = GSON.fromJson(info.body(), MainClass.class);
            String mcbotAvartar = Main.bot.getSelfUser().getAvatarUrl();
            LOGGER.info("유저 '" + user.getAsTag() + "'(" + user.getId() + ") 이(가) 인증역할 갱신을 요청");
            try {
                int status = data.getStatus();
                EmbedBuilder embed = new EmbedBuilder()
                .setFooter("CounterOnline - MCBOT")
                    .setTimestamp(Instant.now())
                    .setThumbnail(mcbotAvartar);
                if (status == 1) {
                    DataClass dataClass = data.getDataClass().get(0);
                    DiscordData discordData = dataClass.getDiscordData();

                    if (discordData.isForce()) {
                        LOGGER.info("유저 '" + user.getAsTag() + "'(" + user.getId() + ") 의 서버측의 인증 거절 요청을 확인. (갱신 거부)");
                        embed
                        .setTitle("역할 갱신 거부")
                        .setDescription("여러 사유로 인하여 유저 데이터 또는 인증 정보를 신뢰할 수 없어 인증 정지 처리되어 있습니다.\n" +
                        "역할 갱신 기능을 사용할 수 없습니다.")
                        .setColor(Color.RED);
                        event.deferReply(true).addEmbeds(embed.build()).queue();
                        return;
                    }
                    if (discordData.isLeave()) {
                        LOGGER.info("유저 '" + user.getAsTag() + "'(" + user.getId() + ") 의 서버 퇴장을 확인. (갱신 거부)");
                        embed
                        .setTitle("역할 갱신 거부")
                        .setDescription("인증 이후, 디스코드 서버를 퇴장하신 것으로 확인되었습니다.\n" +
                        "서버 퇴장 시, 영구적인 인증 불가 상태로 전환됩니다.")
                        .setColor(Color.RED);
                        event.deferReply(true).addEmbeds(embed.build()).queue();
                        return;
                    }
                    if (discordData.getRequestDate() != null && discordData.getVerificateDate() == null) {
                        LOGGER.info("유저 '" + user.getAsTag() + "'(" + user.getId() + ") 이(가) 인증 도중임을 확인. (진행 권유)");
                        int PIN = discordData.getVerificationPIN();
                        embed
                        .setTitle("인증 진행")
                        .setDescription("유저분은 현재 인증 도중임을 확인 하였습니다.\n" + 
                        "아래의 핀을 확인하시고, 인증 채널의 설명을 확인하여 인증을 마저 진행해주시기 바랍니다.")
                        .addField("[ PIN ]", String.valueOf(PIN),true)
                        .setColor(Color.YELLOW);
                        event.deferReply(true).addEmbeds(embed.build()).queue();
                        return;
                    }

                    Role verifyRole = event.getGuild().getRoleById("702154112808124440");
                    LOGGER.info("유저 '"+user.getAsTag()+"'(" + user.getId() + ") 의 정상적인 인증 완료를 확인함.");
                    event.getGuild().addRoleToMember(event.getMember(), verifyRole).queue();
                    LOGGER.info("유저 '"+user.getAsTag()+"'(" + user.getId() + ") 에게 인증역할을 부여함. (갱신 완료)");
                    embed
                    .setTitle("역할 갱신 완료!")
                    .setColor(Color.GREEN)
                    .setDescription("유저분의 인증이 정상적으로 진행되었음을 확인하였습니다!\n\n카운터온라인에서 즐거운 게임되세요!");
                    event.deferReply(true).addEmbeds(embed.build()).queue();
                } else if (status == 0) {
                    LOGGER.info("유저 '" + user.getAsTag() + "'(" + user.getId() + ") 의 미인증을 확인. (인증 진행 요구) ");
                    embed
                        .setTitle("역할 갱신 거부")
                        .setColor(Color.YELLOW)
                        .setDescription("카운터온라인 데이터베이스에서 유저분의 인증 정보가 조회되지 않았습니다.\n" + "카운터온라인의 인증 절차를 먼저 진행하여주세요!")
                            .addField("[ Ch ]", "<#815526191138078720>", true);
                    event.deferReply(true).addEmbeds(embed.build()).queue();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public static class DateSerializer implements JsonDeserializer<Date> {

        static final SimpleDateFormat FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        @Override
        public Date deserialize(JsonElement element, Type type, JsonDeserializationContext context) throws JsonParseException {
            try {
                return FORMAT.parse(element.getAsJsonPrimitive().getAsString());
            } catch (ParseException ignored) {
                return new Date();
            }
        }
    }
}
