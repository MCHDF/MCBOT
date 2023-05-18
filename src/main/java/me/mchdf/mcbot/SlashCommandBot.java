package me.mchdf.mcbot;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.requests.restaction.CommandListUpdateAction;

public class SlashCommandBot {

    static CommandListUpdateAction commands = Main.bot.updateCommands();

    private static final Logger LOGGER = LoggerFactory.getLogger(SlashCommandBot.class);

    public static void initialize() {
        LOGGER.info("Slash Command Initialize...");
        commands.addCommands(
                Commands.slash("clear", "입력한 숫자만큼 채팅을 지워요! (14일이 지난 메시지는 지워지지 않습니다.)")
                        .addOptions(new OptionData(OptionType.INTEGER, "number", "1~100")
                                .setRequired(true)
                                .setRequiredRange(1, 100))
                                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR)),
                Commands.slash("countname", "멤버 수 카운트 채널의 이름을 커스터마이징해요! (카운트 채널을 먼저 지정해야합니다.)")
                        .setGuildOnly(true)
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR)),
                Commands.slash("status", "MCBOT Server Status"),
                Commands.slash("love", "두구두구두구").setGuildOnly(true),
                Commands.slash("info", "특정 유저 혹은 자신의 유저정보를 살펴봅니다.")
                        .addOptions(
                                new OptionData(OptionType.USER, "user", "확인할 유저를 입력해주세요.")
                        ).setGuildOnly(true),
                Commands.slash("log","리메이크 중인 기능입니다.")
                        .addOptions(
                                new OptionData(OptionType.STRING, "type", "설정을 시작할 로그 유형을 선택해주세요.")
                                        .addChoice("입퇴장", "log_entry")
                                        .addChoice("메시지", "log_message")
                                        .setRequired(true)
                        )
                        .setGuildOnly(true)
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR)),
                Commands.slash("카운트채널", "멤버 카운트 채널에 대한 설정을 진행합니다.")
                        .addOptions(
                                new OptionData(OptionType.STRING, "countch_choice", "Select Job")
                                        .addChoice("지정", "countch_set")
                                        .addChoice("확인", "countch_check")
                                        .addChoice("삭제", "countch_delete")
                                        .addChoice("이름 변경", "countch_change_name")
                                        .addChoice("채널 변경", "countch_change_channel")
                                        .setRequired(true)
                        )
                        .setGuildOnly(true)
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR)),
                Commands.slash("ping", "Check Ping"),
                Commands.slash("guild-info", "소속된 길드의 정보를 확인합니다.")
                        .setGuildOnly(true),
                Commands.slash("about", "about MCBOT"),
                Commands.slash("rank", "create xp rank card")
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR))

        ).queue();

        Main.bot.getGuildById(Config.TEST_GUILD_ID).updateCommands().addCommands(
                Commands.slash("test", "only test")
        ).queue();
         
        Main.bot.getGuildById(Config.ZBC_GUILD_ID).updateCommands().addCommands(
                Commands.slash("ticket", "문의를 위한 티켓을 생성합니다.")
                .addOptions(
                        new OptionData(OptionType.STRING, "type", "원하시는 문의 유형을 선택하여주세요!")
                        .addChoice("일반", "slash:type:ticket:normal")
                        .addChoice("이용 정지 소명", "slash:type:ticket:hansei")
                        .addChoice("채팅 정지", "slash:type:ticket:chat")
                        .setRequired(true)
                ),
                Commands.slash("ticket-start", "티켓")
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MODERATE_MEMBERS))
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR))
                        .setGuildOnly(true)
        ).queue();
        
        LOGGER.info("Slash Command Initialize Done!");
    }

}
