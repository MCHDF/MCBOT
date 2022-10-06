package me.mchdf.mcbot.commands;

import java.awt.Color;
import java.time.Instant;

import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;
import me.mchdf.mcbot.xp.XPManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.PrivateChannel;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;

public class MCServices extends ListenerAdapter {

    Button xpButton;
    Button economyButton;
    Button cancel = Button.secondary("mc_service_cancel", "조금만 더 생각해볼게요...").withEmoji(Emoji.fromUnicode("🤔"));
    String contact = "Contact - MCHDF#9999";
    
    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        final User user = event.getAuthor();
        final Message message = event.getMessage();

        if (event.isWebhookMessage()) {
            return;
        }

        if (!message.getContentDisplay().equals("!서비스")) {
            return;
        }

        final UserData data = UserDataManager.getData().getUserData(user);
        final PrivateChannel userChannel = user.openPrivateChannel().complete();
        String XP_SERVICE = "";
        String ECONOMY_SERVICE = "";

        if (data.isAllowedXP()) {
            XP_SERVICE = "XP 서비스를 사용하고 있습니다.";
            xpButton = Button.danger("xp_deny", "이용을 중지할게요!").withEmoji(Emoji.fromUnicode("❌"));
        } else {
            XP_SERVICE = "XP 서비스를 사용하고 있지 않습니다.";
            xpButton = Button.success("xp_agree", "이용하고 싶어요!").withEmoji(Emoji.fromUnicode("⭕"));
        }

        if (data.isAllowedEconomy()) {
            ECONOMY_SERVICE = "Economy 서비스를 사용하고 있습니다.";
            economyButton = Button.danger("eco_deny", "이용을 중지할게요!").withEmoji(Emoji.fromUnicode("❌"));
        } else {
            ECONOMY_SERVICE = "Economy 서비스를 사용하고 있지 않습니다.";
            economyButton = Button.success("eco_agree", "이용하고 싶어요!").withEmoji(Emoji.fromUnicode("⭕")).withDisabled(true);
        }

        MessageEmbed embed = new EmbedBuilder()
        .setTitle("MCBOT 서비스 관리")
        .setAuthor(user.getName())
        .setDescription("MCBOT이 제공하는 서비스를 관리할 수 있습니다.\n\n ! XP, Economy 서비스는 같은 정보를 수집하므로, 개인정보 수집 동의 여부는 두 서비스에 동일하게 적용됩니다. !")
        .addField("[ 수집 정보 ]", " - 유저 고유 ID\n - 유저 닉네임",false)
        .addBlankField(false)
        .setColor(Color.GREEN)
        .setTimestamp(Instant.now())
        .setFooter(contact)
        .setThumbnail(user.getAvatarUrl())
        .addField("[ XP ]", XP_SERVICE, false)
        .addField("[ Eonomy ]", "지원 예정 중입니다.", false)
        .build();

        userChannel.sendMessageEmbeds(embed).setActionRow(
            xpButton,
            economyButton,
            cancel
        ).queue();

        message.addReaction(Emoji.fromUnicode("📲")).queue();
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        switch (event.getComponentId()) {
        case "xp_agree":
            event.getMessage().delete().queue();
            XPManager.allowXPService(event);
            break;
        case "xp_agree_confirm":
            event.getMessage().delete().queue();
            XPManager.allowXPServiceConfirm(event);
            break;
        case "xp_deny":
            event.getMessage().delete().queue();
            XPManager.denyXPService(event);
            break;
        case "xp_deny_confirm":
            event.getMessage().delete().queue();
            XPManager.denyXPServiceConfirm(event);
            break;
        case "mc_service_cancel":
            event.getMessage().delete().queue();
            event.getChannel().asPrivateChannel().sendMessage("MC 서비스 작업을 중단합니다...").queue();
        default:
            break;
        }
    }
}
