package me.mchdf.mcbot.context;

import java.util.List;

import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.Command;
import net.dv8tion.jda.api.interactions.commands.build.CommandData;
import net.dv8tion.jda.api.interactions.commands.build.Commands;

public class ContextMenuBot extends ListenerAdapter {

    /**
     * 글로벌 컨텍스트 메뉴 목록.
     * 등록은 {@link me.mchdf.mcbot.SlashCommandBot}이 슬래시 명령어와 함께 한 번에 처리합니다.
     * (따로 updateCommands()를 호출하면 서로의 목록을 덮어씁니다.)
     */
    public static List<CommandData> commands() {
        return List.of(
                Commands.context(Command.Type.USER, "Get User Avartar"),
                Commands.context(Command.Type.MESSAGE, "Count Words"),
                Commands.context(Command.Type.USER, "Show User Profile")
        );
    }
}
