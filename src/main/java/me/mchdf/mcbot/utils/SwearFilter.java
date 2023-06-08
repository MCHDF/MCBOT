package me.mchdf.mcbot.utils;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

import me.mchdf.mcbot.Main;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SwearFilter {
    public static List<String> zbcSpamList = new ArrayList<>();
    public static List<String> acceptList = new ArrayList<>();

    public static final Logger LOGGER = LoggerFactory.getLogger(SwearFilter.class);

    private static final String FILTER_PATH = "/home/mchdf/filters/";

    public static void InitializeZBCSpam() {

        try {
            Scanner s = new Scanner(new File(FILTER_PATH + "zbcSpam.txt"));
            while (s.hasNext()) {
                zbcSpamList.add(s.next());
            }
            LOGGER.info(zbcSpamList.toString());

            s = new Scanner(new File(FILTER_PATH + "accept.txt"));
            while (s.hasNext()) {
                acceptList.add(s.next());
            }
            LOGGER.info(acceptList.toString());
            s.close();
        } catch (FileNotFoundException e) {
            e.printStackTrace();
        }
    }

    public static List<String> getZBCSpamList() {
        return zbcSpamList;
    }
}
