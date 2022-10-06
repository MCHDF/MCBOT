package me.mchdf.mcbot.utils;

import me.mchdf.mcbot.Main;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.requests.restaction.CommandListUpdateAction;

public class SlashCommand {

    static CommandListUpdateAction commands = Main.bot.updateCommands();

    public static void initialize() {
        commands.addCommands(
                Commands.slash("clear", "입력한 숫자만큼 채팅을 지워요! (14일이 지난 메시지는 지워지지 않습니다.)")
                        .addOptions(
                                new OptionData(OptionType.INTEGER, "number", "1~100")
                                        .setRequired(true)
                                        .setRequiredRange(1, 100)),
                Commands.slash("countname", "멤버 수 카운트 채널의 이름을 커스터마이징해요! (카운트 채널을 먼저 지정해야합니다.)"),
                Commands.slash("about", "MCBOT에 대한 간단한 정보를 표시합니다."));
        commands.queue();
    }
}
