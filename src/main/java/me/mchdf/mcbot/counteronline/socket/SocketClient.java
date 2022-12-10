package me.mchdf.mcbot.counteronline.socket;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import me.mchdf.mcbot.ticket.TicketManagement;

public class SocketClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(SocketClient.class);

    public static Socket socket = null;
    public static boolean sendData = false;
    public static boolean connected = false;

    private static List<String> reservationList = new ArrayList<>();

    public static boolean reopen() {
        if (socket == null) {
            try {
                LOGGER.info("Trying Connect Socket Server...");
                socket = new Socket("localhost", 5768);
                LOGGER.info("Connected to Minis Socket Server");
                connected = true;
            } catch (IOException e) {
                connected = false;
                LOGGER.warn("Error from Connecting Socket Server!");
                e.printStackTrace();
                return false;
            }
        }
        return true;
    }

    public static void run() {

        try {
            if (socket == null) {
                socket = new Socket("localhost", 5768);
                LOGGER.info("Connected to Minis Socket Server");
                connected = true;
            }
        } catch (Exception e) {
            LOGGER.warn("Error from Connecting Socket Server!");
            e.printStackTrace();
            connected = false;
            socket = null;
        }

        while (socket == null) {
            if (TicketManagement.discord_info.startsWith("MCTicket-") || TicketManagement.discord_info.startsWith("MCTicketClose-")) {
                reservationList.add(TicketManagement.discord_info);
                LOGGER.info(TicketManagement.discord_info + " 전송 예약됨");
                TicketManagement.discord_info = "";
                sendData = false;
            }
            reopen();
            try {
                Thread.sleep(TimeUnit.MILLISECONDS.convert(30, TimeUnit.SECONDS));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        while (connected) {
            try {
                Thread.sleep(1);
                if (!sendData) {
                    return;
                }

                if (TicketManagement.discord_info.startsWith("MCTicket-") || TicketManagement.discord_info.startsWith("MCTicketClose-")) {
                    DataInputStream in = new DataInputStream(socket.getInputStream());
                    DataOutputStream out = new DataOutputStream(socket.getOutputStream());
                    if (!reservationList.isEmpty()) {
                        reservationList.forEach(info -> {
                            LOGGER.info(TicketManagement.discord_info);
                            try {
                                out.writeUTF(TicketManagement.discord_info);
                                out.flush();
                                LOGGER.info("전달 완료");
                                LOGGER.info(in.readUTF());
                                TicketManagement.discord_info = "";
                                sendData = false;
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        });
                    } else {
                        LOGGER.info(TicketManagement.discord_info);
                        out.writeUTF(TicketManagement.discord_info);
                        out.flush();
                        LOGGER.info("전달 완료");
                        LOGGER.info(in.readUTF());
                        TicketManagement.discord_info = "";
                        sendData = false;
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }

        }

    }
}