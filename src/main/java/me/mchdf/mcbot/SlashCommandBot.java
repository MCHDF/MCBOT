package me.mchdf.mcbot;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.build.CommandData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;

import java.util.ArrayList;
import java.util.List;

public class SlashCommandBot {

    private static final Logger LOGGER = LoggerFactory.getLogger(SlashCommandBot.class);

    public static void initialize() {
        LOGGER.info("Slash Command Initialize...");

        List<CommandData> mainList = new ArrayList<>();
        List<CommandData> testList = new ArrayList<>();
        List<CommandData> zbcList = new ArrayList<>();

        // Main
        mainList.add(Commands.slash("clear", "입력한 숫자만큼 채팅을 지워요! (14일이 지난 메시지는 지워지지 않습니다.)")
                .addOptions(new OptionData(OptionType.INTEGER, "number", "1~100")
                        .setRequired(true)
                        .setRequiredRange(1, 100))
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MESSAGE_MANAGE)));
        mainList.add(Commands.slash("countname", "멤버 수 카운트 채널의 이름을 커스터마이징해요! (카운트 채널을 먼저 지정해야합니다.)")
                .setGuildOnly(true)
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MANAGE_CHANNEL)));
        mainList.add(Commands.slash("love", "두구두구두구").setGuildOnly(true));
        mainList.add(Commands.slash("info", "특정 유저 혹은 자신의 유저정보를 살펴봅니다.")
                .addOptions(
                        new OptionData(OptionType.USER, "user", "확인할 유저를 입력해주세요.")
                ).setGuildOnly(true));
        mainList.add(Commands.slash("log", "로그를 표시할 채널을 관리합니다.")
                .addOptions(
                        new OptionData(OptionType.STRING, "type", "설정을 시작할 로그 유형을 선택해주세요.")
                                .addChoice("입퇴장 로그", "log_entry")
                                .addChoice("메시지 로그", "log_message")
                                .setRequired(true)
                )
                .setGuildOnly(true)
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR)));
        mainList.add(Commands.slash("countch-manager", "멤버 카운트 채널에 대한 설정을 진행합니다.")
                .addOptions(
                        new OptionData(OptionType.STRING, "option", "Select Job")
                                .addChoice("지정", "countch_set")
                                .addChoice("확인", "countch_check")
                                .addChoice("삭제", "countch_delete")
                                .addChoice("이름 변경", "countch_change_name")
                                .addChoice("채널 변경", "countch_change_channel")
                                .setRequired(true)
                )
                .setGuildOnly(true)
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR)));
        mainList.add(Commands.slash("ping", "핑 확인"));
        mainList.add(Commands.slash("guild-info", "소속된 길드의 정보를 확인합니다.")
                .setGuildOnly(true));
        mainList.add(Commands.slash("about", "MCBOT에 대해 알고싶으신가요?"));
        mainList.add(Commands.slash("xp", "MCBOT XP Service")
                .addOptions(
                        new OptionData(OptionType.STRING, "option", "옵션을 선택해주세요!")
                                .addChoice("랭킹", "xp_ranking")
                                .addChoice("카드", "xp_card")
                                .setRequired(true)
                )
                .setGuildOnly(true));
        mainList.add(Commands.slash("rps", "미니게임 - 가위바위보").setGuildOnly(true));
        mainList.add(Commands.slash("status", "MCBOT 서버 상태를 확인합니다.")
                .addOptions(
                        new OptionData(OptionType.STRING, "type", "옵션을 선택해주세요!")
                                .addChoice("admin", "status_admin")
                                .setRequired(true)
                )
                .setGuildOnly(true)
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MODERATE_MEMBERS)));

        // Test
        testList.add(Commands.slash("test", "only test").setGuildOnly(true));

        // ZBC
        zbcList.add(Commands.slash("ticket", "문의를 위한 티켓을 생성합니다.")
                .addOptions(
                        new OptionData(OptionType.STRING, "type", "원하시는 문의 유형을 선택하여주세요!")
                                .addChoice("일반", "slash:type:ticket:normal")
                                .addChoice("이용 정지 소명", "slash:type:ticket:hansei")
                                .addChoice("채팅 정지", "slash:type:ticket:chat")
                                .setRequired(true)
                ));
        zbcList.add(Commands.slash("ticket-start", "티켓")
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MODERATE_MEMBERS))
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR))
                .setGuildOnly(true));

        zbcList.add(Commands.slash("filter-manager", "필터링 관리 매니저입니다.")
                .addOptions(
                        new OptionData(OptionType.STRING, "option", "관리 옵션을 선택해주세요!")
                                .addChoice("필터 리로드", "filter_reload")
                                .addChoice("필터링 항목 추가", "filter_add")
                                .addChoice("필터링 예외 항목 추가", "filter_ex_add")
                                .setRequired(true)
                )
                .setGuildOnly(true)
                .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR))
        );

        zbcList.forEach(commandData -> Main.bot.getGuildById(Config.ZBC_GUILD_ID).upsertCommand(commandData).queue());
        mainList.forEach(commandData -> Main.bot.upsertCommand(commandData).queue());
        testList.forEach(commandData -> Main.bot.getGuildById(Config.TEST_GUILD_ID).upsertCommand(commandData).queue());
        LOGGER.info("Slash Command Initialize Done!");
    }

}
