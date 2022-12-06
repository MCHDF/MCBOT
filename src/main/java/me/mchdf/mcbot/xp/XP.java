package me.mchdf.mcbot.xp;

import java.awt.*;
import java.time.Instant;

import org.jetbrains.annotations.NotNull;

import me.mchdf.mcbot.query.MCUser;
import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.utils.FileUpload;

public class XP extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        if (!event.isFromGuild()) {
            return;
        }

        if (!event.getName().equals("xp")) {
            return;
        }
        
    }

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if (!event.isFromGuild() || event.isWebhookMessage()) {
            return;
        }

        if (event.getMessage().getContentDisplay().equals("!xp")) {
            if (!event.getMessage().getMentions().getMembers().isEmpty()) {
                User user = event.getMessage().getMentions().getMembers().get(0).getUser();
                UserData data = UserDataManager.getData().getUserData(user);
                if (data.isAllowedXP()) {
                    event.getChannel().sendFiles(FileUpload.fromData(XPManager.getXPCard(user))).queue();
                    return;
                } else {
                    event.getChannel().sendMessage("해당 유저는 XP 서비스에 가입하지 않았습니다.").queue();
                    return;
                }
            } else {
                User user = event.getAuthor();
                UserData data = UserDataManager.getData().getUserData(event.getAuthor());
                if (data == null) {
                    MessageEmbed embed = new EmbedBuilder().setTitle("XP")
                            .setDescription("MCBOT XP 기능을 이용하기 위해서는 일부 개인정보 수집에 동의 해주셔야해요!")
                            .addField("[ 수집될 정보 ]", " - 유저 고유 아이디\n - 유저 닉네임", false)
                            .setColor(Color.YELLOW)
                            .setFooter("MCBOT - XP")
                            .setTimestamp(Instant.now())
                            .build();
                    user.openPrivateChannel()
                            .flatMap(channel -> channel.sendMessageEmbeds(embed).setActionRow(
                                    Button.success("xp_allow", "동의").withEmoji(Emoji.fromUnicode("✅")),
                                    Button.secondary("xp_deny", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔"))))
                            .queue();
                    event.getMessage().addReaction(Emoji.fromUnicode("📲")).queue();
                    return;
                }
                if (data.isAllowedXP()) {
                    event.getChannel().sendFiles(FileUpload.fromData(XPManager.getXPCard(user))).queue();
                } else {
                    MessageEmbed embed = new EmbedBuilder().setTitle("XP")
                            .setDescription("MCBOT XP 기능을 이용하기 위해서는 일부 개인정보 수집에 동의 해주셔야해요!")
                            .setColor(Color.YELLOW)
                            .addField("[ 수집될 정보 ]", " - 유저 고유 아이디\n - 유저 닉네임", false)
                            .setFooter("MCBOT - XP")
                            .setTimestamp(Instant.now())
                            .setFooter("Powered By MCBOT")
                            .build();
                    user.openPrivateChannel()
                            .flatMap(channel -> channel.sendMessageEmbeds(embed).setActionRow(
                                    Button.success("xp_allow", "동의").withEmoji(Emoji.fromUnicode("✅")),
                                    Button.secondary("xp_deny", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔"))))
                            .queue();
                    event.getMessage().addReaction(Emoji.fromUnicode("📲")).queue();
                }
                return;
            }
        }
    }

    @Override
    public void onButtonInteraction(@NotNull ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
            case "xp_allow" -> xpAllow(event);
            case "xp_deny" -> xpDeny(event);
            default -> {
            }
        }
    }

    public void xpAllow(ButtonInteractionEvent event) {
        event.getMessage().delete().queue();
        UserDataManager dataManager = UserDataManager.getData();
        UserData data = new UserData(event.getUser().getId());
        data.setName(event.getUser().getName());
        data.setAllowXP();
        data.setXP(0);
        data.setLevel(1);
        dataManager.addUser(event.getUser(), data);
        MCUser.saveData(event.getUser());
        MessageEmbed embed = new EmbedBuilder()
                .setTitle("🎉 XP 서비스 가입 완료! 🎉")
                .setDescription("MCBOT XP 서비스 가입을 축하합니다!\n\n유저 정보는 MCBOT이 있는 모든 서버에서 동일하게 적용됩니다.\nMCBOT의 또 다른 서비스를 확인하고 싶으시다면, `!서비스` 명령어를 통하여 확인하실 수 있습니다.\n\n모든 서비스는 `!서비스` 명령어를 통해 개인정보 수집 동의 여부를 변경할 수 있어요.")
                .addField("[ 이름 ]", data.getName(), false).addField("[ Level ]", String.valueOf(data.getLevel()), true)
                .addField("[ xp ]", String.valueOf(data.getXP()), true)
                .setTimestamp(Instant.now())
                .setColor(Color.GREEN).build();
        event.getChannel().asPrivateChannel().sendMessageEmbeds(embed).queue();
    }

    public void xpDeny(ButtonInteractionEvent event) {
        event.getMessage().delete().queue();
        event.getChannel().asPrivateChannel().sendMessage("언제든지 다시 시도해주세요!").queue();
    }
}
