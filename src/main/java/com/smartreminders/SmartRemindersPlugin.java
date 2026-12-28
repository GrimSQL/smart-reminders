package com.smartreminders;

import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.util.*;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.InventoryID;
import net.runelite.client.Notifier;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.*;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.*;
import static com.smartreminders.Engine.*;
import static com.smartreminders.Rule.Options;

@PluginDescriptor(name="Smart Reminders", internalName="smart-reminders", description="Alerts for potions, gear charges, skills and random events with custom sounds. Open the bell to configure.",
    tags={
        "alerts","notifications","buffs","boosts","timers","cooldowns","potions","divine","super",
        "combat","magic","ranging","prayer","regeneration","goading","surge","stamina","antifire",
        "venom","poison","imbued","saturated","heart","thralls","vengeance","death","charge",
        "shadow","veil","mark","darkness","slayer","cannon","ammo","skilling","thieving",
        "gear","equipment","charges","blood","fury","raids","toa","cox","nmz",
        "random","events","genie","sounds","wav","custom","overlay","inventory"})
public class SmartRemindersPlugin extends Plugin
{
    @Inject Client client;
    @Inject private ItemManager items;
    @Inject private ClientToolbar toolbar;
    @Inject private OverlayManager overlays;
    @Inject private net.runelite.client.ui.overlay.infobox.InfoBoxManager boxes;
    private HeartTimer heartBox;
    private final Map<String,String> magicStatus = new HashMap<>();
    @Inject private ConfigManager config;
    @Inject private PluginManager plugins;
    @Inject private KeyManager keys;
    @Inject private net.runelite.client.input.MouseManager mouse;
    @Inject @javax.inject.Named("developerMode") boolean developerMode;
    private String divineStatus = "";
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(SmartRemindersPlugin.class);
    @Inject private SmartRemindersConfig settings;
    @Inject private Notifier notifier;
    final Catalogue catalogue = new Catalogue();
    Preferences prefs;
    @Inject com.google.gson.Gson gson;
    ActivityProfiles profiles;
    final ReminderSession session = new ReminderSession();
    Overlap overlap;
    @Inject private net.runelite.client.audio.AudioPlayer audioPlayer;
    @Inject private java.util.concurrent.ScheduledExecutorService executor;
    AudioQueue audio;
    Tracker tracker;
    private NavigationButton button;
    private SmartRemindersOverlay stack;
    private SmartRemindersOverlay.Items outlines;
    private SmartRemindersOverlay.Flash flash;
    private SmartRemindersPanel panel;
    private PotionParty party;
    volatile boolean dancing;
    private BufferedImage bell;
    volatile List<Alert> visible = List.of(), highlights = List.of();
    volatile boolean paused, resetRequested;
    volatile Rule preview;
    private Rule example;
    private int previewEnd, rotation;
    int page;
    volatile ScreenFlash effect;
    final java.util.Queue<Alert> dismissed = new java.util.concurrent.ConcurrentLinkedQueue<>();

    private final HotkeyListener pause = new HotkeyListener(() -> settings.pauseKey())
    {
        @Override public void hotkeyPressed() { toggle(); }
    };

    @Provides SmartRemindersConfig provideConfig(ConfigManager manager) { return manager.getConfig(SmartRemindersConfig.class); }

    net.runelite.client.util.Filepath soundDirectory() throws java.io.IOException
    {
        net.runelite.client.util.Filepath dir = getPluginDirectory().joinSegment("sounds");
        dir.createDirectories();
        return dir;
    }

    @Override protected void startUp()
    {
        prefs = new Preferences(config,gson);
        profiles = new ActivityProfiles(config,gson);
        profiles.load(catalogue.rules);
        tracker = new Tracker(client, items, catalogue);
        audio = new AudioQueue(audioPlayer, executor, this::soundDirectory);
        overlap = new Overlap(config,plugins,catalogue,prefs);
        bell = ImageUtil.loadImageResource(SmartRemindersPlugin.class, "icon.png");
        panel = new SmartRemindersPanel(this);
        button = NavigationButton.builder().tooltip("Smart Reminders").priority(6).panel(panel)
            .icon(ImageUtil.resizeImage(bell, 20,20)).build();
        toolbar.addNavigation(button);
        stack = new SmartRemindersOverlay(this, id -> id > 0 ? items.getImage(id) : bell);
        outlines = new SmartRemindersOverlay.Items(this);
        flash = new SmartRemindersOverlay.Flash(this);
        party = new PotionParty(this);
        overlays.add(party);
        overlays.add(stack);
        mouse.registerMouseListener(stack.clicks);
        overlays.add(outlines);
        overlays.add(flash);
        keys.registerKeyListener(pause);
        paused = false;
    }

    @Override protected void shutDown()
    {
        panel.onDeactivate();
        toolbar.removeNavigation(button);
        mouse.unregisterMouseListener(stack.clicks);
        overlays.remove(party);
        overlays.remove(stack);
        overlays.remove(outlines);
        overlays.remove(flash);
        keys.unregisterKeyListener(pause);
        audio.close();
        clear();
    }

    private void removeHeart()
    {
        if (heartBox != null)
        {
            boxes.removeInfoBox(heartBox);
            heartBox = null;
        }
    }

    private void updateHeart(Rule heart,Input input)
    {
        if (heart == null || HeartTimer.alreadyShown(boxes))
        {
            removeHeart();
            return;
        }
        if (heartBox == null || heartBox.item != input.icon)
        {
            removeHeart();
            heartBox = new HeartTimer(this,items.getImage(input.icon),input.icon,heart.title);
            heartBox.seconds = input.seconds;
            boxes.addInfoBox(heartBox);
        }
        heartBox.seconds = input.seconds;
    }

    private void clear()
    {
        tracker.reset();
        session.reset();
        removeHeart(); dancing = false; visible = highlights = List.of();
        example = preview = null;
        rotation = page = 0;
        effect = null;
        divineStatus = "";
        magicStatus.clear();
        dismissed.clear();
        audio.clear();
    }

    void toggle()
    {
        paused = !paused;
        if (paused)
        {
            removeHeart(); dancing = false; visible = highlights = List.of();
            audio.clear();
            effect = null;
        }
        SwingUtilities.invokeLater(panel::syncPause);
    }

    @Subscribe public void onConfigChanged(net.runelite.client.events.ConfigChanged e)
    {
        if (!Preferences.GROUP.equals(e.getGroup())) return;
        if ("editor".equals(e.getKey()) && "true".equals(e.getNewValue()))
        {
            config.setConfiguration(Preferences.GROUP, "editor", false);
            SwingUtilities.invokeLater(() -> toolbar.openPanel(button));
        }
        else if (Set.of("rows","menuRows","hints","fuzzySearch").contains(e.getKey()))
        {
            prefs.readGeneral();
            SwingUtilities.invokeLater(panel::reload);
        }
    }

    @Subscribe public void onProfileChanged(ProfileChanged e)
    {
        prefs.reload();
        profiles.load(catalogue.rules);
        resetRequested = true;
        SwingUtilities.invokeLater(panel::reload);
    }

    @Subscribe public void onGameStateChanged(GameStateChanged e)
    {
        switch (e.getGameState())
        {
            case LOGIN_SCREEN: case HOPPING: case CONNECTION_LOST: case LOGGING_IN: clear(); break;
            case LOADING: removeHeart(); dancing = false; visible = highlights = List.of(); audio.clear(); break;
            default: break;
        }
    }

    @Subscribe public void onActorDeath(ActorDeath e)
    {
        if (e.getActor() == client.getLocalPlayer()) clear();
    }

    @Subscribe public void onStatChanged(StatChanged e) { tracker.xp(e.getSkill(),e.getXp()); }

    @Subscribe public void onHitsplatApplied(HitsplatApplied e)
    {
        Player p = client.getLocalPlayer();
        if (p == null) return;
        if ((e.getActor() instanceof NPC && e.getHitsplat().isMine())
            || (e.getActor() == p && (p.getInteracting() instanceof NPC || p.getHealthRatio() >= 0)
                && tracker.tick - tracker.signals.theft > 2))
            tracker.signals.combat = tracker.tick;
    }

    @Subscribe public void onMenuOptionClicked(MenuOptionClicked e)
    {
        String option = Text.removeTags(e.getMenuOption()).toLowerCase(Locale.ROOT);
        String name = e.getItemId() > 0 ? items.getItemComposition(e.getItemId()).getName() : Text.removeTags(e.getMenuTarget());
        tracker.action(option, Inventory.key(name,e.getItemId()));
    }

    @Subscribe public void onChatMessage(ChatMessage e)
    {
        if (e.getType() != ChatMessageType.GAMEMESSAGE && e.getType() != ChatMessageType.SPAM) return;
        tracker.signals.message(Text.removeTags(e.getMessage()),tracker.tick,client.getRealSkillLevel(Skill.MAGIC),tracker.bag,catalogue.rules);
    }

    @Subscribe public void onGraphicChanged(GraphicChanged e)
    {
        if (e.getActor() == client.getLocalPlayer()) tracker.signals.effects(e.getActor(),tracker.tick);
    }

    @Subscribe public void onInteractingChanged(InteractingChanged e)
    {
        if (!(e.getSource() instanceof NPC)) return;
        NPC npc = (NPC)e.getSource();
        Rule event = catalogue.random.get(npc.getId());
        Player p = client.getLocalPlayer();
        if (event == null || p == null) return;
        if (e.getTarget() == p && p.getInteracting() != npc) tracker.visitors.put(event,npc);
        else if (e.getTarget() != null && e.getTarget() != p) tracker.visitors.remove(event,npc);
    }

    @Subscribe public void onNpcDespawned(NpcDespawned e)
    {
        tracker.visitors.remove(catalogue.random.get(e.getNpc().getId()),e.getNpc());
    }

    private void deliver(Alert a)
    {
        Options o = a.options;
        String text = a.text + (a.detail.isEmpty() ? "" : " (" + a.detail + ")");
        if (o.desktop) notifier.notify(text);
        if (o.chat) client.addChatMessage(ChatMessageType.CONSOLE, "", Text.escapeJagex(text), null);
        if (o.sound) audio.play(o.file,o.volume,msg -> { if (!msg.equals("Sound played")) panel.feedback(msg); });
        long now = System.nanoTime();
        if (effect == null || !effect.active(now)) effect = ScreenFlash.create(a.rule,o,settings,now);
    }

    @Subscribe public void onGameTick(GameTick e)
    {
        if (resetRequested) { clear(); resetRequested = false; }
        if (client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null
            || client.getItemContainer(InventoryID.INV) == null)
        {
            removeHeart(); dancing = false; visible = highlights = List.of();
            return;
        }
        Rule.Area before = tracker.area;
        tracker.sample();
        if (before != tracker.area || tracker.banking) audio.clear();
        if (before != tracker.area) session.missing = "";
        if (before != tracker.area) { preview = example = null; effect = null; dismissed.clear(); }
        Alert clicked;
        while ((clicked = dismissed.poll()) != null)
        {
            if (clicked.rule == example && "Preview".equals(clicked.detail)) example = null;
            else if (clicked.rule == Rule.GLOBAL && "Bank".equals(clicked.detail)) session.missing = "";
            else { tracker.engine.dismiss(clicked); session.record(RulePicker.name(clicked.rule) + " dismissed"); }
        }
        profiles.detect(tracker);
        session.begin(tracker,profiles);
        if (paused) return;
        Rule heart = null;
        Input heartInput = null;
        boolean dance = false;
        List<Alert> alerts = new ArrayList<>(), banners = new ArrayList<>(), marks = new ArrayList<>();
        Map<Rule,Input> readings = new LinkedHashMap<>();
        Map<Rule,Options> options = new HashMap<>();
        for (Rule r : catalogue.rules)
        {
            Options o = prefs.get(r);
            if (!profiles.enabled(r,o))
            {
                tracker.engine.forget(r);
                session.inactive(r);
                if (session.inspect == r) session.status = o.enabled ? "Disabled by profile" : "Disabled";
                continue;
            }
            if (!o.enabled) { o = prefs.copy(r); o.enabled = true; }
            Input input = tracker.read(r,o);
            readings.put(r,input);
            options.put(r,o);
            session.consider(r,o,input,profiles.data,prefs);
        }
        for (Map.Entry<Rule,Input> entry : readings.entrySet())
        {
            Rule r = entry.getKey();
            Input input = entry.getValue();
            Options o = options.get(r);
            String blocked = session.filter(r,o,input,profiles.data);
            if (!blocked.isEmpty())
            {
                input.reason = blocked;
                tracker.engine.forget(r);
                session.observe(r,o,input,null,tracker);
                continue;
            }
            if (r.title.equals("Cannon low") && input.valid)
            {
                Options critical = prefs.get(catalogue.cannonEmpty);
                if (readings.containsKey(catalogue.cannonEmpty) && session.filter(catalogue.cannonEmpty,critical,readings.get(catalogue.cannonEmpty),profiles.data).isEmpty() && input.value <= critical.limit) input.valid = false;
            }
            if (r.heart() && o.heartTimer && input.valid && input.present && input.seconds > 0 && !(o.bank && tracker.banking))
            {
                heart = r;
                heartInput = input;
            }
            Alert a = tracker.engine.update(r,o,input,tracker.tick);
            session.observe(r,o,input,a,tracker);
            if (developerMode && (r.heart() || r.bit == net.runelite.api.gameval.VarbitID.PRAYER_REGENERATION_POTION_TIMER))
            {
                String status = "carried=" + input.present + " active=" + (input.value > 0)
                    + " allowed=" + input.allowed + " previous=" + o.previous + " visible=" + (a != null && o.banner);
                if (!status.equals(magicStatus.put(r.id,status))) LOG.info("Reminder {} {}",r.title,status);
            }
            if (developerMode && r.bit == net.runelite.api.gameval.VarbitID.DIVINECOMBAT_POTION_TIME)
            {
                String status = "carried=" + input.present + " boosted=" + (input.value > 0) +
                    " allowed=" + input.allowed + " weapon=" + Tracker.weapon(tracker.bag.weapon) +
                    " cannon=" + (tracker.var(net.runelite.api.gameval.VarPlayerID.DROPCANNON) == 4) +
                    " row=" + (a == null || !o.banner ? "hidden" : a.passive ? "timer" : input.value > 0 ? "early" : "due");
                if (!status.equals(divineStatus)) LOG.info("Divine combat {}",status);
                divineStatus = status;
            }
            if (a != null)
            {
                alerts.add(a);
                if (o.danceEnabled() && PotionParty.due(a,input)) dance = true;
            }
        }
        updateHeart(heart,heartInput);
        alerts.sort(Comparator.comparingInt((Alert a) -> -a.options.priority).thenComparingInt(a -> a.start));
        for (Alert a : alerts)
        {
            if (a.options.banner) banners.add(a);
            if (a.options.highlight && !a.passive) marks.add(a);
            if (a.notify) deliver(a);
        }
        if (!session.missing.isEmpty())
        {
            Options check = new Options(Rule.GLOBAL);
            banners.add(0,new Alert(Rule.GLOBAL,check,"Missing: " + session.missing,"Bank",0,tracker.tick,false));
        }
        if (preview != null)
        {
            example = preview;
            preview = null;
            previewEnd = tracker.tick + 10;
            effect = ScreenFlash.create(example,prefs.get(example),settings,System.nanoTime());
        }
        if (example != null && tracker.tick < previewEnd)
        {
            Options o = prefs.get(example);
            if (o.danceEnabled() && (example == Rule.GLOBAL || PotionParty.potion(example))) dance = true;
            banners.add(0, new Alert(example,o,o.message.isEmpty() ? example.title : o.message,
                "Preview",tracker.bag.ids.getOrDefault(example.item,example.icon),tracker.tick,false));
        }
        if (banners.size() <= prefs.rows || visible.size() != banners.size()) rotation = page = 0;
        else if (++rotation >= 6) { rotation = 0; page++; }
        dancing = dance;
        Rule inspecting = session.inspect;
        if (inspecting != null && banners.size() > prefs.rows &&
            banners.stream().anyMatch(a -> a.rule == inspecting) &&
            SmartRemindersOverlay.page(banners,prefs.rows,page).stream().noneMatch(a -> a.rule == inspecting))
            session.status += " / Waiting for page";
        visible = banners;
        highlights = marks;
    }
}
