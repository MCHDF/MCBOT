package me.mchdf.mcbot.commands;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.Scanner;

import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.interactions.components.text.TextInput;
import net.dv8tion.jda.api.interactions.components.text.TextInputStyle;
import net.dv8tion.jda.api.interactions.modals.Modal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.utils.SwearFilter;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class FilterManager extends ListenerAdapter {

    private static final String FILTER_PATH = "/home/mchdf/filters/";
    private static final Logger LOGGER = LoggerFactory.getLogger(FilterManager.class);

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("filter-manager")) {
            return;
        }

        switch (event.getOption("option").getAsString()) {
            case "filter_reload" -> {
                try {
                    SwearFilter.zbcSpamList.clear();
                    Scanner s = new Scanner(new File(FILTER_PATH + "zbcSpam.txt"));
                    while (s.hasNext()) {
                        SwearFilter.zbcSpamList.add(s.next());
                    }
                    LOGGER.info(SwearFilter.zbcSpamList.toString());

                    SwearFilter.acceptList.clear();
                    s = new Scanner(new File(FILTER_PATH + "accept.txt"));
                    while (s.hasNext()) {
                        SwearFilter.acceptList.add(s.next());
                    }
                    LOGGER.info(SwearFilter.acceptList.toString());
                    s.close();

                    event.reply("리로드 성공").setEphemeral(true).queue();
                } catch (FileNotFoundException e) {
                    e.printStackTrace();
                }
            }
            case "filter_add" -> {
                Modal.Builder modal = Modal.create("modal:filter_add", "필터링 항목 추가");
                TextInput input = TextInput.create("txt:filter_add_input", "추가할 항목", TextInputStyle.SHORT)
                        .setPlaceholder("ex) https://example.com/")
                        .build();
                modal
                        .addActionRow(input);
                event.replyModal(modal.build()).queue();

            }
            case "filter_ex_add" -> {
                Modal.Builder modal = Modal.create("modal:filter_ex_add", "필터링 예외 항목 추가");
                TextInput input = TextInput.create("txt:filter_ex_add_input", "추가할 항목", TextInputStyle.SHORT)
                        .setPlaceholder("ex) https://example.com/")
                        .build();
                modal
                        .addActionRow(input);
                event.replyModal(modal.build()).queue();
            }
        }

    }

    @Override
    public void onModalInteraction(ModalInteractionEvent event) {

        switch (event.getModalId()) {
            case "modal:filter_add" -> {
                try {
                    SwearFilter.zbcSpamList.add(event.getValue("txt:filter_add_input").getAsString());
                    File file = new File(FILTER_PATH + "zbcSpam.txt");
                    if (file.exists()) {
                        file.delete();
                        file.createNewFile();
                    }

                    FileWriter writer = new FileWriter(file);
                    PrintWriter printWriter = new PrintWriter(writer);

                    SwearFilter.zbcSpamList.forEach(printWriter::println);
                    printWriter.close();

                    event.reply("필터링 항목 추가 및 갱신이 완료되었습니다." +
                            "```" + SwearFilter.zbcSpamList.toString() + "```").setEphemeral(true).queue();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
            case "modal:filter_ex_add" -> {
                try {
                    SwearFilter.acceptList.add(event.getValue("txt:filter_ex_add_input").getAsString());
                    File file = new File(FILTER_PATH + "accept.txt");
                    if (file.exists()) {
                        file.delete();
                        file.createNewFile();
                    }

                    FileWriter writer = new FileWriter(file);
                    PrintWriter printWriter = new PrintWriter(writer);

                    SwearFilter.acceptList.forEach(printWriter::println);
                    printWriter.close();

                    event.reply("필터링 예외 항목 추가 및 갱신이 완료되었습니다." +
                            "```" + SwearFilter.acceptList.toString() + "```").setEphemeral(true).queue();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }
}
