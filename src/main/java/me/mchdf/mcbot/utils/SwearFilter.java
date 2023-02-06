package me.mchdf.mcbot.utils;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SwearFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(SwearFilter.class);

    private static List<String> swearList = new ArrayList<>();
    private static List<String> spamList = new ArrayList<>();

    public static List<String> zbcSwearList = new ArrayList<>();
    public static List<String> zbcSpamList = new ArrayList<>();

    public static void initializeSwearFilterList() {
        try {
            Scanner s = new Scanner(new File(Config.FILTER_PATH + "/swearWords.txt"));
            LOGGER.info("Initialize Swear Word List...");
            while (s.hasNext()) {
                swearList.add(s.next());
            }
            s.close();
            LOGGER.debug(swearList.toString());
            LOGGER.info("Swear Words Initialize Done!");
        } catch (FileNotFoundException e) {
            LOGGER.warn("필터링 초기화 도중 문제가 발생하였습니다.");
            e.printStackTrace();
        }
    }

    public static List<String> getSwearList() {
        return swearList;
    }

    public static void InitializeSpamFilterList() {
        try {
            Scanner s = new Scanner(new File(Config.FILTER_PATH + "/spamWords.txt"));
            LOGGER.info("Initialize Spam Word List...");
            while (s.hasNext()) {
                spamList.add(s.next());
            }
            s.close();
            LOGGER.debug(spamList.toString());
            LOGGER.info("Spam Words Initialize Done!");
        } catch (FileNotFoundException e) {
            LOGGER.warn("필터링 초기화 도중 문제가 발생하였습니다.");
            e.printStackTrace();
        }
    }

    public static List<String> getSpamList() {
        return spamList;
    }

    public static void initializeZBCSwear() {
        try {
            Scanner s = new Scanner(new File(Config.ZBC_FILTER_PATH + "/zbcSwear.txt"));
            LOGGER.info("Initialize ZBC Swear Word List...");
            while (s.hasNext()) {
                zbcSwearList.add(s.next());
            }
            s.close();
            LOGGER.info("ZBC Swear Words Initialize Done!");
        } catch (FileNotFoundException e) {
            LOGGER.warn("필터링 초기화 도중 문제가 발생하였습니다.");
            e.printStackTrace();
        }
    }

    public static List<String> getZBCSwearList() {
        return zbcSwearList;
    }

    public static void InitializeZBCSpam() {
        try {
            Scanner s = new Scanner(new File(Config.ZBC_FILTER_PATH + "/zbcSpam.txt"));
            LOGGER.info("Initialize ZBC Spam Word List...");
            while (s.hasNext()) {
                zbcSpamList.add(s.next());
            }
            s.close();
            LOGGER.info("ZBC Spam Words Initialize Done!");
        } catch (FileNotFoundException e) {
            LOGGER.warn("필터링 초기화 도중 문제가 발생하였습니다.");
            e.printStackTrace();
        }
    }

    public static List<String> getZBCSpamList() {
        return zbcSpamList;
    }
}
