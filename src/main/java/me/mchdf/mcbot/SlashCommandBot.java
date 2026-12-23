package me.mchdf.mcbot;

import me.mchdf.mcbot.context.ContextMenuBot;
import me.mchdf.mcbot.ticket.SkinSupport;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.interactions.InteractionContextType;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.CommandData;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 슬래시 명령어 + 컨텍스트 메뉴 등록.
 * <p>
 * 범위(글로벌 / ZBC 길드)마다 {@code updateCommands()}를 한 번만 호출해
 * Discord 쪽 명령어 목록을 코드의 목록과 정확히 일치시킵니다.
 * 코드에서 지운 명령어는 Discord에서도 제거되고, 요청 순서에 따른 덮어쓰기도 생기지 않습니다.
 * <p>
 * 전송 전에 같은 범위 안의 (타입, 이름) 중복과, 글로벌과 길드 사이의 중복을 검사합니다.
 * 중복이 있으면 아무것도 등록하지 않고 예외를 던집니다.
 */
public class SlashCommandBot {

    private static final Logger LOGGER = LoggerFactory.getLogger(SlashCommandBot.class);

    public static void initialize() {
        LOGGER.info("Command Initialize...");

        List<CommandData> globalCommands = new ArrayList<>(globalSlashCommands());
        globalCommands.addAll(ContextMenuBot.commands());
        List<CommandData> zbcCommands = zbcSlashCommands();

        validate("Global", globalCommands);
        validate("ZBC", zbcCommands);
        validateNoOverlap(globalCommands, zbcCommands);

        Main.bot.updateCommands()
                .addCommands(globalCommands)
                .queue(
                        registered -> LOGGER.info("Global Commands registered ({}) - {}", registered.size(), names(globalCommands)),
                        error -> LOGGER.error("Global Commands registration failed", error)
                );

        Guild zbc = Main.bot.getGuildById(Config.ZBC_GUILD_ID);
        if (zbc == null) {
            LOGGER.warn("ZBC guild ({}) not found. Skipping guild command registration.", Config.ZBC_GUILD_ID);
        } else {
            zbc.updateCommands()
                    .addCommands(zbcCommands)
                    .queue(
                            registered -> LOGGER.info("ZBC Commands registered ({}) - {}", registered.size(), names(zbcCommands)),
                            error -> LOGGER.error("ZBC Commands registration failed", error)
                    );
        }

        LOGGER.info("Command Initialize Done! (requests queued)");
    }

    private static List<CommandData> globalSlashCommands() {
        return List.of(
                Commands.slash("roulette", "러시안룰렛 미니게임"),
                Commands.slash("dice", "주사위를 굴려 높은 숫자가 나오는 쪽이 이기는 간단한 미니게임입니다."),
                Commands.slash("c", "그저 숫자가 늘어날뿐....")
                        .setContexts(InteractionContextType.GUILD),
                Commands.slash("love", "두구두구두구")
                        .setContexts(InteractionContextType.GUILD),
                Commands.slash("info", "특정 유저 혹은 자신의 유저정보를 살펴봅니다.")
                        .addOptions(new OptionData(OptionType.USER, "user", "확인할 유저를 입력해주세요."))
                        .setContexts(InteractionContextType.GUILD),
                Commands.slash("info-manager", "/info로 다른 유저의 정보를 볼 수 있는지 설정합니다.")
                        .addOptions(new OptionData(OptionType.STRING, "option", "확인하거나 바꿀 설정을 선택해주세요.")
                                .addChoice("확인", "info_check")
                                .addChoice("타인 조회 허용", "info_allow")
                                .addChoice("타인 조회 금지", "info_deny")
                                .setRequired(true))
                        .setContexts(InteractionContextType.GUILD)
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR)),
                Commands.slash("log", "서버 로그를 관리합니다.")
                        .addSubcommands(new SubcommandData("setup", "로그 채널 설정 패널을 엽니다."))
                        .setContexts(InteractionContextType.GUILD)
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR)),
                Commands.slash("countch-manager", "멤버 카운트 채널에 대한 설정을 진행합니다.")
                        .addOptions(new OptionData(OptionType.STRING, "option", "Select Job")
                                .addChoice("지정", "countch_set")
                                .addChoice("확인", "countch_check")
                                .addChoice("삭제", "countch_delete")
                                .addChoice("이름 변경", "countch_change_name")
                                .addChoice("채널 변경", "countch_change_channel")
                                .setRequired(true))
                        .setContexts(InteractionContextType.GUILD)
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR)),
                Commands.slash("ping", "핑 확인"),
                Commands.slash("guild-info", "소속된 길드의 정보를 확인합니다.")
                        .setContexts(InteractionContextType.GUILD),
                Commands.slash("about", "MCBOT에 대해 알고싶으신가요?"),
                Commands.slash("xp", "MCBOT XP Service")
                        .addOptions(new OptionData(OptionType.STRING, "option", "옵션을 선택해주세요!")
                                .addChoice("랭킹", "xp_ranking")
                                .addChoice("카드", "xp_card")
                                .addChoice("카드 수정", "xp_card_edit")
                                .setRequired(true)),
                Commands.slash("rps", "미니게임 - 가위바위보")
        );
    }

    private static List<CommandData> zbcSlashCommands() {
        OptionData ticketType = new OptionData(OptionType.STRING, "type", "원하시는 문의 유형을 선택하여주세요!")
                .addChoice("일반", "slash:type:ticket:normal")
                .addChoice("이용 정지 소명", "slash:type:ticket:hansei")
                .addChoice("채팅 정지", "slash:type:ticket:chat")
                .setRequired(true);
        if (SkinSupport.isAvailableIn(Config.ZBC_GUILD_ID)) {
            ticketType.addChoice("스킨 지원", "slash:type:ticket:serve");
        }
        return List.of(
                Commands.slash("ticket", "문의를 위한 티켓을 생성합니다.")
                        .addOptions(ticketType),
                Commands.slash("ticket-start", "티켓")
                        .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.ADMINISTRATOR))
        );
    }

    /** Discord는 같은 범위 안에서 (타입, 이름) 조합이 유일해야 합니다. */
    private static void validate(String scope, List<CommandData> commands) {
        Set<String> seen = new HashSet<>();
        Set<String> duplicates = new LinkedHashSet<>();
        for (CommandData command : commands) {
            if (!seen.add(key(command))) {
                duplicates.add(key(command));
            }
        }
        if (!duplicates.isEmpty()) {
            throw new IllegalStateException(scope + " 범위에 중복된 명령어가 있습니다: " + duplicates);
        }
    }

    /** 글로벌과 길드에 같은 명령어가 있으면 해당 길드에서 두 번 보이므로 막습니다. */
    private static void validateNoOverlap(List<CommandData> global, List<CommandData> guild) {
        Set<String> globalKeys = new HashSet<>();
        global.forEach(command -> globalKeys.add(key(command)));
        Set<String> overlap = new LinkedHashSet<>();
        for (CommandData command : guild) {
            if (globalKeys.contains(key(command))) {
                overlap.add(key(command));
            }
        }
        if (!overlap.isEmpty()) {
            throw new IllegalStateException("글로벌과 ZBC 길드에 동시에 등록된 명령어가 있습니다: " + overlap);
        }
    }

    private static String key(CommandData command) {
        return command.getType() + ":" + command.getName();
    }

    private static List<String> names(List<CommandData> commands) {
        return commands.stream().map(CommandData::getName).toList();
    }

}
