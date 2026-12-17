package com.snakeandtrap.room;

import com.snakeandtrap.model.Player;

import java.io.Serializable;

/**
 * Represents a player inside a Room lobby before and during a match.
 */
public class RoomPlayer implements Serializable {

    private static final long serialVersionUID = 1L;

    private String playerId;
    private String name;
    private String color;
    private boolean host;
    private boolean ready;
    private boolean connected = true;
    private boolean bot;

    public RoomPlayer() {}

    public RoomPlayer(String playerId, String name, String color, boolean host, boolean bot) {
        this.playerId = playerId;
        this.name = name;
        this.color = color;
        this.host = host;
        this.bot = bot;
        this.ready = bot; // bots are always ready
        this.connected = true;
    }

    public RoomPlayer copy() {
        RoomPlayer rp = new RoomPlayer(playerId, name, color, host, bot);
        rp.ready = this.ready;
        rp.connected = this.connected;
        return rp;
    }

    public Player toGamePlayer() {
        Player p = new Player(playerId, name, color);
        p.setHost(host);
        p.setReady(ready);
        p.setConnected(connected);
        p.setBot(bot);
        return p;
    }

    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public boolean isHost() { return host; }
    public void setHost(boolean host) { this.host = host; }
    public boolean isReady() { return ready; }
    public void setReady(boolean ready) { this.ready = ready; }
    public boolean isConnected() { return connected; }
    public void setConnected(boolean connected) { this.connected = connected; }
    public boolean isBot() { return bot; }
    public void setBot(boolean bot) { this.bot = bot; }
}
