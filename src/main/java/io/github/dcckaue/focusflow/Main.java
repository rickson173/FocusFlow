package io.github.dcckaue.focusflow;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.*;
import javafx.animation.*;
import javafx.util.Duration;
import java.time.*;
import io.github.dcckaue.focusflow.core.net.NearbyDevices;
import java.time.format.DateTimeFormatter;
import java.util.*;

public final class Main extends Application {
    private final BorderPane root = new BorderPane();
    private final Confetti confetti = new Confetti();
    private final VBox content = new VBox(18);
    private final Map<String, Button> navigation = new LinkedHashMap<>();
    private final PageTransitions pageTransitions = new PageTransitions();
    private final Region navIndicator = new Region();
    private TranslateTransition navSlide;
    private boolean navigationReady;
    private ScrollPane workspaceScroll;
    private String tr(String value) { return UiLanguage.text(value, "en".equals(java.util.prefs.Preferences.userNodeForPackage(Main.class).get("ui.language", "pt"))); }
    private boolean isEnglishUi() { return "en".equals(java.util.prefs.Preferences.userNodeForPackage(Main.class).get("ui.language", "pt")); }
    private Locale uiLocale() { return isEnglishUi()?Locale.US:Locale.forLanguageTag("pt-BR"); }
    private final Label clock = new Label("50:00");
    private final Label timerState = new Label(tr("Pronto para começar"));
    private final Label sessionCount = new Label("0");
    private final Label focusTime = new Label("0h 00m");
    private final Button start = new Button(tr("Iniciar sessão"));
    private final Button reset = new Button(tr("Reiniciar"));
    private Timeline ticker, reminderTicker;
    private final FloatingClock floatingClock = new FloatingClock();
    private final DesktopToast desktopToast = new DesktopToast();
    private final SlimePet slimePet = new SlimePet();
    private final AnimatedBrandClock brandClock = new AnimatedBrandClock();
    private final SnowEffect snowEffect = new SnowEffect();
    private final FireEffect fireEffect = new FireEffect();
    private final CosmicEffect cosmicEffect = new CosmicEffect();
    private Region petSidebarSpace;
    private final java.util.prefs.Preferences localPrefs = java.util.prefs.Preferences.userNodeForPackage(Main.class);
    private final CheckBox floatingEnabled = new CheckBox(tr("Mostrar contador flutuante no canto superior direito"));
    private boolean slimePetEnabled = localPrefs.getBoolean("slime.pixel.enabled", false);
    private boolean snowTheme = localPrefs.getBoolean("elemental.snow", false);
    private boolean fireTheme = localPrefs.getBoolean("elemental.fire", false);
    private boolean cosmicTheme = localPrefs.getBoolean("elemental.cosmic", false);
    private Stage window;
    private java.awt.TrayIcon trayIcon;
    private final AppSettings appStore = new AppSettings();
    private AppSettings.Options preferences = AppSettings.DEFAULT;
    private boolean preferencesWritable = true;
    private final NotificationSettings notificationStore = new NotificationSettings();
    private NotificationSettings.Options notifications = NotificationSettings.DEFAULT;
    private boolean notificationWritable = true, exiting, closePromptOpen;
    private LocalDate taskReminderDay, goalReminderDay;
    private final Label notificationBanner = new Label();
    private PauseTransition bannerTimeout;

    private final DebugClock debugClock = new DebugClock(System::nanoTime);
    private final FocusTimer countdown = new FocusTimer(debugClock::now);
    private boolean debugOpen, debugInterval, debugStarting, focusJournaled;
    private UUID intervalId;
    private Instant intervalStarted;
    private final ComboBox<GoalChoice> focusGoal = new ComboBox<>();
    private final Map<Label,String> focusCaptions = new LinkedHashMap<>();
    private final ComboBox<TaskChoice> focusTask = new ComboBox<>();
    private final Spinner<Integer> focusDuration = new Spinner<>(1, 180, 50);
    private final Spinner<Integer> breakDuration = new Spinner<>(1, 60, 10);
    private final javafx.scene.shape.Arc timerArc = new javafx.scene.shape.Arc(0, 0, 108, 108, 90, 0);
    private final javafx.scene.shape.Circle timerFullRing = new javafx.scene.shape.Circle(108);
    private final StackPane timerDial = new StackPane();
    private final TimerMotion timerMotion = new TimerMotion(timerDial, timerArc, timerFullRing);
    private final AnimationTimer ringPulse = new AnimationTimer() {
        @Override public void handle(long now) { if (currentPage.equals("Focus") && ViewportMotion.visible(timerDial) && MotionSettings.decorative(MotionSettings.Effect.TIMER)) updateRing(); }
    };
    private final Label phaseLabel = new Label();
    private final Label activeLabel = new Label();
    private final Button switchPhase = new Button(tr("Descansar"));
    private final Label weeklyMetric = new Label("—");
    private boolean resting, refreshingChoices;
    private String currentPage = "Dashboard";
    private static final String PLANNING = "Tarefas e objetivos";
    private String planningTab = "Tarefas";
    private record TaskChoice(UUID id, String name) { @Override public String toString() { return name; } }
    private final SessionStore sessionStore = new SessionStore();
    private boolean sessionsWritable = true;
    private String sessionGoalName, sessionTaskName;
    private Instant sessionStarted;
    private final List<SessionStore.FocusSession> sessions = new ArrayList<>();
    private UUID sessionGoal, sessionTask;
    private int sessionMinutes;
    private final VBox timer = new VBox(14);
    private final GoalStore goalStore = new GoalStore();
    private final List<GoalStore.Goal> goals = new ArrayList<>();
    private boolean goalsWritable = true;
    private boolean showArchived;
    private String goalSearch = "";
    private final TaskStore taskStore = new TaskStore();
    private final List<TaskStore.Task> tasks = new ArrayList<>();
    private boolean tasksWritable = true;
    private String taskSearch = "", taskFilter = "Pendentes";
    private YearMonth taskCalendarMonth = YearMonth.now();
    private LocalDate selectedTaskDate;
    private boolean taskCalendarExpanded = false;

    public static void main(String[] args) { launch(args); }

    private Timeline syncTicker;
    private long nextSyncRetry;
    private boolean waitingRemoteFinish;
    private long nextFinishCheck;
    private boolean autoApplyPlanning = localPrefs.getBoolean("sync.auto.planning",true);
    private String syncApplyStatus="";
    private NearbyDevices.Responder nearbyResponder;
    private final Map<UUID,String> nearbyNames=new HashMap<>();
    private boolean syncDetailsExpanded=false;
    private final DesktopSyncTransport syncTransport = new DesktopSyncTransport();
    private final DesktopSyncCenter syncCenter = new DesktopSyncCenter(syncTransport);

    private static final String PROFILE_NAME = "profile.name";
    private static final String PROFILE_BIRTH = "profile.birthDate";

    private boolean chooseLanguageOnFirstLaunch() {
        String saved = localPrefs.get("ui.language", "");
        if (("pt".equals(saved) || "en".equals(saved))
                && !localPrefs.get(PROFILE_NAME, "").isBlank()
                && validBirthDate(localPrefs.get(PROFILE_BIRTH, "")) != null) return true;
        return showWelcome(false);
    }

    private static LocalDate validBirthDate(String text) {
        try {
            LocalDate date = LocalDate.parse(text.strip());
            return date.isAfter(LocalDate.now()) || date.getYear() < 1 ? null : date;
        } catch (java.time.DateTimeException ex) { return null; }
    }

    // Local profile only: no changes to tasks, history, backups or sync protocol.
    private boolean showWelcome(boolean fromDebug) {
        Dialog<ButtonType> dialog = new Dialog<>();
        if (fromDebug) dialog.initOwner(window);
        dialog.setTitle("FocusFlow");
        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().setAll(themeSheets());
        pane.getStyleClass().add("focusflow-dialog");
        ButtonType save = new ButtonType("Continuar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        pane.getButtonTypes().addAll(save, cancel);
        Button accept = (Button) pane.lookupButton(save);
        Button dismiss = (Button) pane.lookupButton(cancel);
        accept.getStyleClass().add("primary"); dismiss.getStyleClass().add("secondary");
        ComboBox<String> language = new ComboBox<>();
        language.getItems().setAll("Português (Brasil)", "English (US)");
        language.getSelectionModel().select(isEnglishUi() ? 1 : 0);
        TextField name = new TextField(localPrefs.get(PROFILE_NAME, ""));
        TextField birth = new TextField(localPrefs.get(PROFILE_BIRTH, ""));
        Label heading = label("", "heading"), description = label("", "muted");
        Label languageLabel = label("", "section-title"), nameLabel = label("", "section-title"), birthLabel = label("", "section-title");
        Label privacy = label("", "muted"), error = label("", "muted");
        description.setWrapText(true); privacy.setWrapText(true); error.setWrapText(true);
        name.setMaxWidth(Double.MAX_VALUE); birth.setMaxWidth(Double.MAX_VALUE); language.setMaxWidth(Double.MAX_VALUE);
        java.util.function.BiFunction<String,String,String> text = (pt,en) -> language.getSelectionModel().getSelectedIndex()==1 ? en : pt;
        Runnable refresh = () -> {
            heading.setText(text.apply("Bem-vindo ao FocusFlow!", "Welcome to FocusFlow!"));
            description.setText(text.apply("Personalize sua experiência para começar.", "Personalize your experience to get started."));
            languageLabel.setText(text.apply("Idioma", "Language"));
            nameLabel.setText(text.apply("Nome", "Name")); name.setPromptText(text.apply("Como podemos chamar você?", "What should we call you?"));
            birthLabel.setText(text.apply("Data de nascimento", "Date of birth")); birth.setPromptText(text.apply("AAAA-MM-DD (ex.: 2000-05-24)", "YYYY-MM-DD (e.g. 2000-05-24)"));
            privacy.setText(text.apply("Seu perfil fica neste computador e não é enviado aos dispositivos conectados.", "Your profile stays on this computer and is not sent to connected devices."));
            accept.setText(text.apply("Continuar", "Continue"));
            dismiss.setText(fromDebug ? text.apply("Cancelar", "Cancel") : text.apply("Sair", "Exit"));
            error.setText("");
        };
        language.setOnAction(e -> refresh.run()); refresh.run();
        VBox fields = new VBox(10, heading, description, languageLabel, language, nameLabel, name, birthLabel, birth, privacy, error);
        fields.setPadding(new Insets(18)); fields.setPrefWidth(430); pane.setContent(fields);
        accept.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            String cleaned = name.getText().strip(); LocalDate date = validBirthDate(birth.getText());
            if (cleaned.isEmpty() || cleaned.length() > 120) {
                error.setText(text.apply("Informe um nome de até 120 caracteres.", "Enter a name of up to 120 characters.")); name.requestFocus(); e.consume(); return;
            }
            if (date == null) {
                error.setText(text.apply("Informe uma data válida, no formato AAAA-MM-DD, que não esteja no futuro.", "Enter a valid date in YYYY-MM-DD format that is not in the future.")); birth.requestFocus(); e.consume(); return;
            }
            String[] keys = {"ui.language", PROFILE_NAME, PROFILE_BIRTH};
            String[] previous = Arrays.stream(keys).map(k -> localPrefs.get(k, null)).toArray(String[]::new);
            try {
                localPrefs.put(keys[0], language.getSelectionModel().getSelectedIndex()==1 ? "en" : "pt");
                localPrefs.put(keys[1], cleaned); localPrefs.put(keys[2], date.toString()); localPrefs.flush();
            } catch (java.util.prefs.BackingStoreException | RuntimeException ex) {
                for (int i=0;i<keys.length;i++) { if(previous[i]==null) localPrefs.remove(keys[i]); else localPrefs.put(keys[i],previous[i]); }
                try { localPrefs.flush(); } catch (java.util.prefs.BackingStoreException ignored) {}
                error.setText(text.apply("Não foi possível salvar o perfil. Tente novamente.", "Could not save your profile. Please try again.")); e.consume();
            }
        });
        boolean saved = dialog.showAndWait().orElse(cancel)==save;
        if (saved && fromDebug) {
            navigation.forEach((key, button) -> button.setText(tr(key)));
            refreshFocusLanguage();
            showPage(currentPage);
        }
        return saved;
    }

    @Override public void start(Stage stage) {
        window=stage;
        try { LocalData.open(AppSettings.directory()); }
        catch(java.io.IOException ex) {
            var error=new Alert(Alert.AlertType.ERROR,"Não foi possível abrir os dados do FocusFlow. Nenhum dado foi substituído.\n"+ex.getMessage()+"\n"+Objects.toString(ex.getCause(),""),ButtonType.OK);
            error.setTitle("FocusFlow — armazenamento local");error.setHeaderText("Falha ao abrir os dados");error.showAndWait();
            exiting=true;Platform.exit();return;
        }
        if (!chooseLanguageOnFirstLaunch()) { exiting=true; Platform.exit(); return; }
        timerState.setText(tr("Pronto para começar"));
        start.setText(tr("Iniciar sessão"));
        reset.setText(tr("Reiniciar"));
        switchPhase.setText(tr("Descansar"));
        floatingEnabled.setText(tr("Mostrar contador flutuante no canto superior direito"));
        if(cosmicTheme){snowTheme=false;fireTheme=false;}else if(fireTheme)snowTheme=false;
        try { preferences=appStore.load(); } catch(java.io.IOException ex){preferencesWritable=false;}
        focusDuration.getValueFactory().setValue(preferences.focus()); breakDuration.getValueFactory().setValue(preferences.rest());
        try { notifications=notificationStore.load(); } catch(java.io.IOException ex){notificationWritable=false;}
        root.getStyleClass().add("root-pane");
        notificationBanner.setWrapText(true); notificationBanner.setPadding(new Insets(10));
        notificationBanner.setStyle("-fx-background-color: #493477; -fx-text-fill: white;");
        notificationBanner.setMaxWidth(Double.MAX_VALUE); notificationBanner.setVisible(false); notificationBanner.setManaged(false);
        root.setTop(notificationBanner);
        bannerTimeout=new PauseTransition(Duration.seconds(12));
        bannerTimeout.setOnFinished(e->DialogMotion.hideBanner(notificationBanner));
        root.setLeft(sidebar());
        content.setPadding(new Insets(28));
        ScrollPane scroll = new ScrollPane(content); workspaceScroll = scroll;
        scroll.setFitToWidth(true); scroll.getStyleClass().add("workspace");
        root.setCenter(scroll);
        try { goals.addAll(goalStore.load()); } catch (java.io.IOException ex) { goalsWritable = false; }
        try { tasks.addAll(taskStore.load()); } catch (java.io.IOException ex) { tasksWritable = false; }
        try { sessions.addAll(sessionStore.load()); } catch (java.io.IOException ex) { sessionsWritable = false; }
        configureTimer();
        showPage("Dashboard");
        StackPane windowLayers = new StackPane(root, snowEffect.canvas(), fireEffect.canvas(), cosmicEffect.canvas(), confetti.canvas(), slimePet.node());
        snowEffect.attach(windowLayers, petSidebarSpace, scroll, stage);
        fireEffect.attach(windowLayers, petSidebarSpace, scroll, stage);
        cosmicEffect.attach(windowLayers, petSidebarSpace, scroll, stage);
        slimePet.attach(windowLayers, content, scroll, petSidebarSpace, timer, stage);
        slimePet.setEnabled(slimePetEnabled);
        slimePet.setTheme(cosmicTheme ? "cosmic" : fireTheme ? "fire" : snowTheme ? "snow" : "classic");
        Scene scene = new Scene(windowLayers, 1100, 720);
        MicroInteractions.install(scene);
        scene.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.TAB && e.isControlDown() && !e.isAltDown() && !e.isShiftDown()) {
                e.consume(); if (!debugOpen) openDebug();
            }
        });
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/app.css")).toExternalForm());
        stage.setTitle("FocusFlow — "+GitHubUpdates.displayVersion()+(GitHubUpdates.development()?" | BUILD "+GitHubUpdates.BUILD:"")); stage.setMinWidth(780); stage.setMinHeight(580);
        stage.getIcons().add(new javafx.scene.image.Image(Objects.requireNonNull(getClass().getResourceAsStream("/icons/focusflow.png"))));
        stage.setScene(scene); applyTheme(); stage.show();
        try { restoreActiveFocus(LocalData.activeFocus(),0); }
        catch(java.io.IOException ex){showThemedDialog(new Alert(Alert.AlertType.ERROR,"Não foi possível recuperar o intervalo. Os dados foram preservados.\n"+ex.getMessage()));exiting=true;Platform.exit();return;}
        Platform.runLater(() -> { moveNavIndicator(false); navigationReady = true; });
        stage.setOnCloseRequest(e->{if(!exiting){e.consume();requestWindowClose();}});
        reminderTicker=new Timeline(new KeyFrame(Duration.minutes(1),e->checkReminders())); reminderTicker.setCycleCount(Animation.INDEFINITE);reminderTicker.play();
        Platform.runLater(this::checkReminders);
        syncTicker=new Timeline(new KeyFrame(Duration.millis(500),e->{maintainSyncConnection();autoApplySync();pollDirectPairing();refreshConnectionLabels();}));
        syncTicker.setCycleCount(Animation.INDEFINITE);syncTicker.play();
        Platform.runLater(this::maintainSyncConnection);
        startReleaseChecks();
        if (!sessionsWritable) showThemedDialog(new Alert(Alert.AlertType.ERROR, "Não foi possível carregar o histórico. Arquivo preservado; novas sessões de foco bloqueadas para evitar perda de dados."));
    }

    // Public release checks are separate from development update ZIPs.
    private static final long UPDATE_INTERVAL_NANOS = java.util.concurrent.TimeUnit.MINUTES.toNanos(30);
    private Timeline releaseTicker;
    private PauseTransition releaseStartup;
    private boolean releaseBusy, releaseDialogOpen;
    private long lastReleaseCheck;
    private String updateText(String pt,String en){return "en".equals(localPrefs.get("ui.language","pt"))?en:pt;}
    private void startReleaseChecks(){
        if(GitHubUpdates.development())return;
        releaseStartup=new PauseTransition(Duration.seconds(3));
        releaseStartup.setOnFinished(e->checkPublicRelease(false));releaseStartup.play();
        releaseTicker=new Timeline(new KeyFrame(Duration.minutes(1),e->checkPublicRelease(false)));
        releaseTicker.setCycleCount(Animation.INDEFINITE);releaseTicker.play();
        window.focusedProperty().addListener((o,old,focused)->{
            if(focused)checkPublicRelease(false);
        });
    }
    private void checkPublicRelease(boolean manual){
        if(GitHubUpdates.development())return;
        if(exiting||window==null||!window.isShowing())return;
        if(!manual&&(window.isIconified()||locked()||closePromptOpen||!window.isFocused()))return;
        if(releaseBusy||releaseDialogOpen||installingRelease){if(manual)notifyUser("FocusFlow",updateText("Verificação já em andamento.","Update check already running."),false);return;}
        if(!manual&&lastReleaseCheck!=0&&System.nanoTime()-lastReleaseCheck<UPDATE_INTERVAL_NANOS)return;
        releaseBusy=true;lastReleaseCheck=System.nanoTime();
        if(manual)notifyUser("FocusFlow",updateText("Verificando atualizações...","Checking for updates..."),false);
        Thread worker=new Thread(()->{
            ReleaseSupport.Result result=null;Exception failure=null;
            try{result=GitHubUpdates.check();}catch(Exception ex){failure=ex;}
            ReleaseSupport.Result found=result;Exception error=failure;
            Platform.runLater(()->{
                releaseBusy=false;
                if(exiting||window==null)return;
                if(!window.isShowing()||window.isIconified()){lastReleaseCheck=0;return;}
                if(!manual&&(!window.isFocused()||locked()||closePromptOpen)){lastReleaseCheck=0;return;}
                if(error!=null){if(manual)notifyUser("FocusFlow",updateText("Não foi possível consultar o GitHub. Confira a conexão e tente novamente.","Could not check GitHub. Check your connection and try again."),false);return;}
                if(found.status==ReleaseSupport.Status.AVAILABLE){showReleaseOffer(found);return;}
                if(!manual)return;
                String message=switch(found.status){
                    case CURRENT -> updateText("Nenhuma atualização mais recente disponível.","No newer update available.");
                    case NO_ASSET -> updateText("A nova release ainda não contém o arquivo Windows oficial.","The new release does not yet include the official Windows file.");
                    case NO_RELEASE -> updateText("Nenhuma release pública acessível encontrada.","No accessible public release found.");
                    default -> updateText("A versão publicada não segue o padrão v1.0.0.","The published version does not match the v1.0.0 format.");
                };
                notifyUser("FocusFlow",message,false);
            });
        },"focusflow-release-check");worker.setDaemon(true);worker.start();
    }
    private void showReleaseOffer(ReleaseSupport.Result result){
        if(releaseDialogOpen)return;
        releaseDialogOpen=true;
        try{
            boolean internal=result.incremental!=null && IncrementalUpdate.installation()!=null;
            ButtonType download=new ButtonType(internal?updateText("Atualizar agora","Update now"):updateText("Baixar atualização","Download update"),ButtonBar.ButtonData.OK_DONE);
            ButtonType later=new ButtonType(updateText("Lembrar mais tarde","Remind me later"),ButtonBar.ButtonData.CANCEL_CLOSE);
            Dialog<ButtonType> dialog=new Dialog<>();
            dialog.setTitle(updateText("Nova atualização disponível!","New update available!"));
            Label versions=label(updateText("Versão instalada: ","Installed version: ")+GitHubUpdates.VERSION+"\n"+updateText("Nova versão: ","New version: ")+result.version,"section-title");
            versions.setWrapText(true);
            Label notes=label(result.notes.isBlank()?updateText("Atualização oficial do FocusFlow.","Official FocusFlow update."):result.notes,"muted");
            notes.setWrapText(true);notes.setMaxWidth(Double.MAX_VALUE);
            ScrollPane notesScroll=new ScrollPane(notes);notesScroll.setFitToWidth(true);notesScroll.setPrefViewportHeight(145);notesScroll.setMaxHeight(185);
            Label instructions=label(internal?updateText("O FocusFlow baixará o pacote incremental, verificará os arquivos e reiniciará. Finalize qualquer sessão de foco antes de continuar.","FocusFlow will download and verify the incremental package and restart. Finish any focus session first."):updateText("O navegador baixará o ZIP oficial do GitHub. Salve suas sessões, feche o programa (inclusive na bandeja) e extraia a nova versão em outra pasta.","Your browser will download the official GitHub ZIP. Save your sessions, exit the app (including the tray), and extract the new version into another folder."),"muted");
            instructions.setWrapText(true);instructions.setMaxWidth(430);
            VBox body=new VBox(12,versions,label(updateText("O que há de novo","What's new"),"section-title"),notesScroll,instructions);body.setPrefWidth(440);
            dialog.getDialogPane().setContent(body);dialog.getDialogPane().getButtonTypes().setAll(download,later);
            if(showThemedDialog(dialog).orElse(later)==download){
                if(internal)installRelease(result);else openFullRelease(result);
            }
        }finally{releaseDialogOpen=false;}
    }

    private boolean installingRelease;
    private void openFullRelease(ReleaseSupport.Result result){
        try{getHostServices().showDocument(result.download);}catch(Exception ex){notifyUser("FocusFlow",updateText("Não foi possível abrir o navegador.","Could not open the browser."),false);}
    }
    private void installRelease(ReleaseSupport.Result result){
        if(installingRelease||exiting)return;
        if(locked()){notifyUser("FocusFlow",updateText("Finalize a sessão de foco antes de atualizar.","Finish the focus session before updating."),false);return;}
        installingRelease=true;
        Dialog<ButtonType> progress=new Dialog<>();progress.initOwner(window);progress.setTitle(updateText("Atualizando FocusFlow","Updating FocusFlow"));
        Label status=new Label(updateText("Baixando e verificando a atualização...","Downloading and verifying the update..."));status.setWrapText(true);
        ProgressBar bar=new ProgressBar(-1);bar.setMaxWidth(Double.MAX_VALUE);
        VBox box=new VBox(12,new Label(GitHubUpdates.VERSION+" → "+result.version),status,bar);box.setPrefWidth(420);
        progress.getDialogPane().setContent(box);progress.getDialogPane().getStylesheets().setAll(themeSheets());progress.getDialogPane().getStyleClass().add("focusflow-dialog");progress.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        progress.getDialogPane().lookupButton(ButtonType.CLOSE).setDisable(true);
        progress.setOnCloseRequest(e->{if(installingRelease)e.consume();});
        progress.show();
        Thread worker=new Thread(()->{
            try{
                IncrementalUpdate.Prepared ready=IncrementalUpdate.prepare(result,p->Platform.runLater(()->bar.setProgress(p)));
                Platform.runLater(()->{
                    try{
                        if(exiting||locked())throw new IllegalStateException("Focus session active or application closing");
                        status.setText(updateText("Instalando e reiniciando...","Installing and restarting..."));
                        ready.launch(); installingRelease=false;progress.close();exiting=true;Platform.exit();
                    }catch(Exception ex){releaseInstallFailure(progress,result,ex);}
                });
            }catch(Exception ex){Platform.runLater(()->releaseInstallFailure(progress,result,ex));}
        },"focusflow-incremental-update");worker.setDaemon(true);worker.start();
    }
    private void releaseInstallFailure(Dialog<ButtonType> dialog,ReleaseSupport.Result result,Exception ex){
        installingRelease=false;dialog.close();
        Alert alert=new Alert(Alert.AlertType.CONFIRMATION,updateText("Não foi possível preparar a atualização incremental. Nenhum arquivo instalado foi alterado. Baixar o pacote completo?","Could not prepare the incremental update. No installed files were changed. Download the full package?")+"\n\n"+ex.getMessage(),ButtonType.YES,ButtonType.NO);
        if(showThemedDialog(alert).orElse(ButtonType.NO)==ButtonType.YES)openFullRelease(result);
    }

    private VBox sidebar() {
        VBox side = new VBox(9); side.getStyleClass().add("sidebar"); side.setPrefWidth(215); side.setPadding(new Insets(24, 14, 18, 14));
        Label brand = label("FocusFlow", "brand"); Label subtitle = label(tr("SEU TEMPO, SEU RITMO"), "eyebrow");
        var logo = new StackPane(); logo.getStyleClass().add("brand-mark");
        logo.setMinSize(34,34); logo.setPrefSize(34,34); logo.setMaxSize(34,34);
        logo.getChildren().add(brandClock.node());
        brandClock.attach(window);
        HBox branding = new HBox(9, logo, brand); branding.setAlignment(Pos.CENTER_LEFT);
        side.getChildren().addAll(branding, subtitle, new Separator());
        String[] names = {"Dashboard", PLANNING, "Focus", "Histórico", "Configurações"};
        int[] icons = {0, 1, 3, 4, 5};
        VBox navList = new VBox(9);
        navIndicator.getStyleClass().add("nav-indicator");
        navIndicator.setManaged(false); navIndicator.setMouseTransparent(true);
        StackPane navStack = new StackPane(navIndicator, navList);
        navStack.setAlignment(Pos.TOP_LEFT);
        navList.widthProperty().addListener((o,a,b) -> moveNavIndicator(false));
        for (int i = 0; i < names.length; i++) {
            String name = names[i]; Button b = new Button(tr(name), sidebarIcon(icons[i])); b.setGraphicTextGap(12);
            b.getStyleClass().add("nav"); b.setMaxWidth(Double.MAX_VALUE); b.setAlignment(Pos.CENTER_LEFT);
            b.setOnAction(e -> showPage(name)); navigation.put(name, b); navList.getChildren().add(b);
            b.layoutYProperty().addListener((o,a,v) -> { if (name.equals(currentPage)) moveNavIndicator(false); });
            b.heightProperty().addListener((o,a,v) -> { if (name.equals(currentPage)) moveNavIndicator(false); });
            TranslateTransition hover = new TranslateTransition(Duration.millis(120), b.getGraphic());
            hover.setInterpolator(Interpolator.EASE_BOTH);
            b.hoverProperty().addListener((o,a,on) -> { hover.stop(); if(!MotionSettings.decorative(MotionSettings.Effect.NAVIGATION)){b.getGraphic().setTranslateX(0);return;} hover.setDuration(Duration.millis(MotionSettings.duration(120))); hover.setToX(on ? 2 : 0); hover.play(); });
        }
        side.getChildren().add(navStack);
        Region spacer = new Region(); petSidebarSpace=spacer; VBox.setVgrow(spacer, Priority.ALWAYS);
        side.getChildren().addAll(spacer, label("●  Modo local", "online"), label("v"+GitHubUpdates.displayVersion()+" · Desktop", "muted")); return side;
    }

    private Region sidebarIcon(int index) {
        String[] paths = {
            "M3 3 H10 V10 H3 Z M14 3 H21 V10 H14 Z M3 14 H10 V21 H3 Z M14 14 H21 V21 H14 Z",
            "M8 3 H20 V21 H4 V7 H8 M8 3 V7 H4 M8 13 L11 16 L17 10",
            "M22 12 A10 10 0 1 1 2 12 A10 10 0 1 1 22 12 M18 12 A6 6 0 1 1 6 12 A6 6 0 1 1 18 12 M14 12 A2 2 0 1 1 10 12 A2 2 0 1 1 14 12",
            "M12 5 A9 9 0 1 1 11.99 5 M9 2 H15 M12 2 V5 M18 7 L21 4 M12 9 V14 L15 16",
            "M3 11 A9 9 0 1 1 5 18 M3 4 V11 H10 M12 7 V12 L16 14",
            "M10 2 H14 L15 5 L18 6 L21 5 L23 9 L21 12 L21 14 L23 17 L21 20 L18 19 L15 20 L14 23 H10 L9 20 L6 19 L3 20 L1 17 L3 14 V12 L1 9 L3 5 L6 6 L9 5 Z M16 12 A4 4 0 1 1 8 12 A4 4 0 1 1 16 12"
        };
        var shape = new javafx.scene.shape.SVGPath(); shape.setContent(paths[index]);
        shape.setFill(javafx.scene.paint.Color.TRANSPARENT); shape.setStrokeWidth(1.7);
        shape.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND); shape.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        shape.getStyleClass().add("nav-icon-line");
        StackPane icon = new StackPane(shape); icon.setMinSize(26,26); icon.setPrefSize(26,26); icon.setMaxSize(26,26);
        icon.setMouseTransparent(true); return icon;
    }

    private void moveNavIndicator(boolean animate) {
        Button target = navigation.get(currentPage);
        if (target == null || target.getWidth() <= 0 || target.getHeight() <= 0) return;
        if (navSlide != null) navSlide.stop();
        navIndicator.resizeRelocate(0, 0, target.getWidth(), target.getHeight());
        double y = target.getLayoutY();
        if (!animate || !MotionSettings.enabled(MotionSettings.Effect.NAVIGATION)) { navIndicator.setTranslateY(y); return; }
        navSlide = new TranslateTransition(Duration.millis(MotionSettings.duration(220)), navIndicator);
        navSlide.setToY(y); navSlide.setInterpolator(Interpolator.EASE_BOTH); navSlide.play();
    }

    private void showPage(String requested) {
        String previous = currentPage;
        renderPage(requested);
        boolean changed = !Objects.equals(previous, currentPage);
        if (changed && workspaceScroll != null) workspaceScroll.setVvalue(0);
        if (changed) {
            moveNavIndicator(navigationReady);
            if (navigationReady) {
                var order = new ArrayList<>(navigation.keySet());
                pageTransitions.enter(content, order.indexOf(currentPage) >= order.indexOf(previous) ? 1 : -1);
            }
        }
    }

    private void renderPage(String requested) {
        if (requested.equals("Tarefas") || requested.equals("Objetivos")) planningTab = requested;
        String name = requested.equals("Tarefas") || requested.equals("Objetivos") ? PLANNING : requested;
        currentPage = name;
        content.setSpacing(name.equals("Dashboard") ? 12 : 18);
        content.setPadding(new Insets(name.equals("Dashboard") ? 20 : 28));
        refreshFocusChoices();
        refreshMetrics();
        navigation.forEach((n,b) -> { b.getStyleClass().remove("selected"); if(n.equals(name)) b.getStyleClass().add("selected"); });
        // Keep the timer running independently of the visible page.
        if (timer.getParent() instanceof Pane p) p.getChildren().remove(timer);
        content.getChildren().clear();
        if (name.equals("Dashboard")) { dashboard(); return; }
        content.getChildren().addAll(label(tr(name), "heading"), label(tr(description(name)), "muted"));
        if (name.equals(PLANNING)) { planningPage(); return; }
        if (name.equals("Focus")) {
            HBox centered = new HBox(timer); centered.setAlignment(Pos.TOP_CENTER);
            HBox.setHgrow(timer, Priority.ALWAYS); content.getChildren().add(centered); return;
        }
        if (name.equals("Histórico")) { historyPage(); return; }
        if (name.equals("Configurações")) { notificationPage(); return; }
        VBox empty = panel(); empty.setAlignment(Pos.CENTER); empty.setMinHeight(250);
        empty.getChildren().addAll(label(tr("Em desenvolvimento"), "section-title"), label("Esta área será implementada nos próximos updates.", "muted"));
        content.getChildren().add(empty);
    }

    private String description(String name) {
        return switch(name) {
            case PLANNING -> "Organize suas atividades e metas de dedicação em um só lugar.";
            case "Focus" -> "Dedique um intervalo de concentração ao que importa.";
            case "Histórico" -> "Consulte suas sessões realizadas.";
            default -> "Personalize sua experiência local.";
        };
    }

    private boolean dashboardDetailed;
    private void dashboard() {
        var title=label("Dashboard", "heading");
        var date=label(LocalDate.now().format(DateTimeFormatter.ofPattern(isEnglishUi()?"EEEE, MMMM d":"EEEE, d 'de' MMMM",uiLocale())),"muted");
        VBox heading=new VBox(3,title,date); HBox.setHgrow(heading,Priority.ALWAYS);
        Button begin=new Button(tr("Abrir Focus"),settingsGlyph("focus","#ffffff"));
        begin.getStyleClass().add("primary"); begin.setOnAction(e->showPage("Focus"));
        HBox header=new HBox(12,heading,begin); header.setAlignment(Pos.CENTER_LEFT);
        var overview=new Button(tr("Visão geral")); var details=new Button(tr("Estatísticas"));
        overview.getStyleClass().addAll("dashboard-tab",dashboardDetailed?"secondary":"primary");
        details.getStyleClass().addAll("dashboard-tab",dashboardDetailed?"primary":"secondary");
        overview.setOnAction(e->switchDashboard(false)); details.setOnAction(e->switchDashboard(true));
        HBox tabs=new HBox(8,overview,details);
        content.getChildren().addAll(header,tabs);
        if (!sessionsWritable || !goalsWritable || !tasksWritable)
            content.getChildren().add(label("Alguns dados estão indisponíveis. Os arquivos originais foram preservados.", "task-overdue"));
        if(dashboardDetailed) dashboardAnalytics(); else dashboardOverview();
    }
    private void switchDashboard(boolean detailed) {
        if(dashboardDetailed==detailed)return;
        dashboardDetailed=detailed;
        showPage("Dashboard");
        if(workspaceScroll!=null)workspaceScroll.setVvalue(0);
    }
    private HBox dashboardSectionHeader(String name,String kind,String color,String action,Runnable onAction) {
        var tile=new StackPane(settingsGlyph(kind,color)); tile.setMinSize(34,34);tile.setPrefSize(34,34);tile.setMaxSize(34,34);
        tile.setStyle("-fx-background-color: "+color+"20; -fx-background-radius: 9;");
        var title=label(name,"section-title"); HBox.setHgrow(title,Priority.ALWAYS);title.setMaxWidth(Double.MAX_VALUE);
        var button=new Button(action);button.getStyleClass().add("dashboard-link");button.setOnAction(e->onAction.run());
        var row=new HBox(10,tile,title,button);row.setAlignment(Pos.CENTER_LEFT);return row;
    }
    private void dashboardOverview() {
        var today=LocalDate.now();var zone=ZoneId.systemDefault();
        var daily=StatisticsMetrics.total(StatisticsMetrics.between(sessions,today,today.plusDays(1),zone),zone);
        Label count=sessionsWritable?DashboardMotion.counter(daily.count(),Long::toString):new Label("—");
        Label minutes=sessionsWritable?DashboardMotion.counter(daily.minutes(),this::formatMinutes):new Label("—");
        Label streak=sessionsWritable?DashboardMotion.counter(StatisticsMetrics.streak(sessions,today,zone),n->n+(n==1?" dia":" dias")):new Label("—");
        FlowPane cards=dashboardResponsiveRow(3,570,dashboardMetric("Pomodoros hoje",count,"focus","#a78bfa"),dashboardMetric("Foco hoje",minutes,"clock","#38bdf8"),dashboardMetric("Sequência atual",streak,"flame","#fb923c"));
        for(var card:cards.getChildren()) {if(card instanceof Region r)r.setMinWidth(0);DashboardMotion.reveal(card,180);}
        Tooltip.install(streak,new Tooltip("Dias consecutivos com sessões concluídas, até hoje ou ontem."));
        content.getChildren().add(cards);
        if(sessionsWritable && sessions.isEmpty()) {
            content.getChildren().add(dashboardEmpty("Seu primeiro pomodoro aparecerá aqui.","focus"));
        }
        VBox active=dashboardQuickPanel();
        active.getChildren().add(dashboardSectionHeader("Metas ativas","target","#a78bfa","Ver todas",()->{showArchived=false;goalSearch="";showPage("Objetivos");}));
        Tooltip.install(active.getChildren().get(0),new Tooltip("Progresso geral das metas atuais: "+weeklyMetric.getText()));
        var currentGoals=goals.stream().filter(g->!g.archived()).toList();
        if(!goalsWritable)active.getChildren().add(label(tr("Objetivos indisponíveis."),"muted"));
        else if(currentGoals.isEmpty()) {
            ((HBox)active.getChildren().get(0)).getChildren().remove(2);
            Button add=new Button(tr("Criar objetivo"));add.getStyleClass().addAll("secondary","dashboard-quick-action");add.setOnAction(e->{showArchived=false;goalSearch="";showPage("Objetivos");editGoal(null);});active.getChildren().add(add);
        } else {
            for(var g:currentGoals.stream().limit(3).toList()) {
                var revision=g.at(today); VBox info=new VBox(5);info.setMinWidth(0);HBox.setHgrow(info,Priority.ALWAYS);
                var name=dashboardQuickTitle(g.name());
                Label status=label("—","muted");status.getStyleClass().add("dashboard-quick-count");status.setWrapText(false);
                HBox titleRow=new HBox(8,name,status);titleRow.setAlignment(Pos.CENTER_LEFT);
                info.getChildren().add(titleRow);
                if(sessionsWritable && revision.isPresent()) {
                    var r=revision.get();long done=periodSessions(g,r,today).size();boolean complete=done>=r.target();
                    status.setText(done+"/"+r.target());
                    var bar=DashboardMotion.progress(Math.min(1.0,(double)done/r.target()));bar.setMaxWidth(Double.MAX_VALUE);
                    bar.getStyleClass().add("dashboard-quick-progress");
                    if(complete){bar.getStyleClass().add("dashboard-goal-complete");status.getStyleClass().add("dashboard-goal-success");status.setText("✓ "+status.getText());}
                    info.getChildren().add(bar);
                    Tooltip.install(status,new Tooltip(r.period()+" · "+done+" de "+r.target()+" pomodoros"+(complete?" · Meta atingida":"")));
                    Tooltip.install(bar,new Tooltip(r.period()+" · "+Math.round(100.0*Math.min(1.0,(double)done/r.target()))+"%"));
                }
                var row=new HBox(10,dashboardQuickIcon(g.category()),info);row.setAlignment(Pos.CENTER_LEFT);row.getStyleClass().add("dashboard-quick-row");active.getChildren().add(row);
            }
            if(currentGoals.size()>3)active.getChildren().add(label("+ "+(currentGoals.size()-3)+" outras metas","muted"));
        }
        VBox upcoming=dashboardQuickPanel();
        upcoming.getChildren().add(dashboardSectionHeader("Próximas tarefas","task","#38bdf8","Ver todas",()->{taskSearch="";taskFilter="Pendentes";selectedTaskDate=null;showPage("Tarefas");}));
        var pending=tasks.stream().filter(t->!t.done()).sorted(Comparator.comparing(TaskStore.Task::due,Comparator.nullsLast(Comparator.naturalOrder())).thenComparingInt(t->switch(t.priority()){case ALTA -> 0;case NORMAL -> 1;case BAIXA -> 2;})).toList();
        if(!tasksWritable)upcoming.getChildren().add(label(tr("Tarefas indisponíveis."),"muted"));
        else if(pending.isEmpty()) {
            ((HBox)upcoming.getChildren().get(0)).getChildren().remove(2);
            Button add=new Button(tr("Criar tarefa"));add.getStyleClass().addAll("secondary","dashboard-quick-action");add.setOnAction(e->{taskSearch="";taskFilter="Pendentes";selectedTaskDate=null;showPage("Tarefas");editTask(null);});upcoming.getChildren().add(add);
        } else {
            for(var t:pending.stream().limit(3).toList()) {
                var due=t.due();boolean late=due!=null&&due.isBefore(today);boolean isToday=today.equals(due);
                String when=due==null?"Sem prazo":isToday?"Hoje":due.equals(today.plusDays(1))?"Amanhã":late?"Atrasada":due.format(DateTimeFormatter.ofPattern("dd MMM",uiLocale()));
                var name=dashboardQuickTitle(t.title());
                var priority=new Region();priority.setMinSize(7,7);priority.setPrefSize(7,7);priority.setMaxSize(7,7);
                priority.getStyleClass().addAll("dashboard-priority-dot","dashboard-priority-"+t.priority().name().toLowerCase(Locale.ROOT));
                Tooltip.install(priority,new Tooltip("Prioridade: "+t.priority().name().toLowerCase(Locale.ROOT)));
                var deadline=label(when,"muted");deadline.setWrapText(false);deadline.getStyleClass().add("dashboard-deadline");
                if(late)deadline.getStyleClass().add("dashboard-deadline-late");else if(isToday)deadline.getStyleClass().add("dashboard-deadline-today");else if(today.plusDays(1).equals(due))deadline.getStyleClass().add("dashboard-deadline-next");
                if(due!=null)Tooltip.install(deadline,new Tooltip(due.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))));
                var row=new HBox(9,dashboardQuickIcon(t.category()),priority,name,deadline);row.setAlignment(Pos.CENTER_LEFT);row.getStyleClass().add("dashboard-quick-row");upcoming.getChildren().add(row);
            }
            if(pending.size()>3)upcoming.getChildren().add(label("+ "+(pending.size()-3)+" outras tarefas","muted"));
        }
        content.getChildren().add(dashboardResponsiveRow(2,850,active,upcoming));DashboardMotion.reveal(active,180);DashboardMotion.reveal(upcoming,180);
        if(sessionsWritable){var calendar=consistencyCalendar(today.getYear(),today,zone);content.getChildren().add(calendar);DashboardMotion.reveal(calendar,280);}
    }

    // Keep the existing nodes attached while resizing, so pending viewport animations survive.
    private FlowPane dashboardResponsiveRow(int columns, double breakpoint, Region... cards) {
        FlowPane row=new FlowPane(10,10); row.setAlignment(Pos.TOP_LEFT); row.setMinWidth(0);
        row.setPrefWrapLength(breakpoint);
        row.getChildren().addAll(cards);
        java.util.function.DoubleConsumer resize=width->{
            if(width<=0)return;
            int count=width>=breakpoint?columns:1;
            double size=Math.max(0,Math.floor((width-(count-1)*row.getHgap())/count));
            for(Region card:cards){card.setMinWidth(0);card.setPrefWidth(size);card.setMaxWidth(size);}
        };
        resize.accept(breakpoint);
        row.widthProperty().addListener((o,a,b)->resize.accept(b.doubleValue()));
        return row;
    }
    private HBox dashboardEmpty(String message,String kind) {
        var glyph=settingsGlyph(kind,preferences.light()?"#64748b":"#94a3b8");
        glyph.setScaleX(.72);glyph.setScaleY(.72);
        var text=label(message,"muted");text.setMinWidth(0);HBox.setHgrow(text,Priority.ALWAYS);
        var row=new HBox(8,glyph,text);row.setAlignment(Pos.CENTER_LEFT);row.getStyleClass().add("dashboard-empty");
        return row;
    }
    private VBox dashboardQuickPanel() {
        VBox card=panel();card.getStyleClass().addAll("dashboard-section","dashboard-quick-panel");
        card.setPadding(new Insets(13,16,13,16));card.setSpacing(7);return card;
    }
    private Label dashboardQuickTitle(String text) {
        var name=label(text,"dashboard-row-title");name.setWrapText(false);name.setMinWidth(0);name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name,Priority.ALWAYS);Tooltip.install(name,new Tooltip(text));return name;
    }
    private StackPane dashboardQuickIcon(String category) {
        var tile=categoryIcon(category);tile.setMinSize(32,32);tile.setPrefSize(32,32);tile.setMaxSize(32,32);
        tile.getChildren().get(0).setScaleX(.78);tile.getChildren().get(0).setScaleY(.78);return tile;
    }

    private String formatMinutes(long mins) { return String.format("%dh %02dm", mins / 60, mins % 60); }

    private void planningPage() {
        HBox tabs = new HBox(8); tabs.setAlignment(Pos.CENTER_LEFT); tabs.getStyleClass().add("planning-tabs");
        for (String tab : List.of("Tarefas", "Objetivos")) {
            Button button = new Button(tr(tab), sidebarIcon(tab.equals("Tarefas") ? 1 : 2)); button.setGraphicTextGap(8);
            button.getStyleClass().add(tab.equals(planningTab) ? "primary" : "secondary");
            button.setMinWidth(145); button.getStyleClass().add("planning-tab");
            button.setOnAction(e -> showPage(tab));
            tabs.getChildren().add(button);
        }
        Region space = new Region(); HBox.setHgrow(space, Priority.ALWAYS);
        Button templates = new Button(tr("Modelos opcionais")); templates.getStyleClass().addAll("secondary", "planning-action"); templates.setDisable(planningTab.equals("Objetivos") ? !goalsWritable : !tasksWritable); templates.setOnAction(e -> showTemplates(planningTab.equals("Objetivos")));
        tabs.getChildren().addAll(space, templates); content.getChildren().add(tabs);
        if (planningTab.equals("Objetivos")) goalsPage(); else tasksPage();
    }

    private Label planningTag(String text, String style) {
        Label tag = label(text, style); tag.getStyleClass().add("planning-tag"); return tag;
    }

    private StackPane categoryIcon(String category) {
        String color = switch(category) {
            case "Trabalho" -> "#60a5fa"; case "Estudo" -> "#a78bfa";
            case "Lazer" -> "#4ade80"; case "Filmes e séries" -> "#f472b6";
            case "Tecnologia" -> "#38bdf8"; case "Leitura" -> "#fbbf24";
            case "Organização" -> "#818cf8"; case "Bem-estar" -> "#2dd4bf";
            case "Finanças" -> "#34d399"; case "Sem categoria" -> "#94a3b8"; default -> "#fb923c";
        };
        String path = switch(category) {
            case "Trabalho" -> "M4 7 H20 Q21 7 21 9 V19 Q21 20 19 20 H5 Q3 20 3 18 V9 Q3 7 4 7 M8 7 V4 H16 V7 M3 13 H21 M10 13 V15 H14 V13";
            case "Estudo" -> "M2 9 L12 4 L22 9 L12 14 Z M6 11 V17 Q12 21 18 17 V11 M22 9 V15";
            case "Lazer" -> "M7 6 H17 Q20 6 21 11 L22 16 Q22 21 18 18 L15 15 H9 L6 18 Q2 21 2 16 L3 11 Q4 6 7 6 M8 9 V15 M5 12 H11 M16 10 H16.1 M19 13 H19.1";
            case "Filmes e séries" -> "M3 9 H21 V20 H3 Z M3 9 L2 5 L20 1 L21 5 Z M7 4 L10 8 M14 2 L17 6 M3 13 H21";
            case "Tecnologia" -> "M8 6 L2 12 L8 18 M16 6 L22 12 L16 18 M14 4 L10 20";
            case "Leitura" -> "M12 6 Q8 2 3 4 V19 Q8 17 12 21 Q16 17 21 19 V4 Q16 2 12 6 V21";
            case "Organização" -> "M4 5 H20 Q21 5 21 7 V21 H3 V7 Q3 5 4 5 M7 2 V8 M17 2 V8 M3 11 H21 M8 16 L11 19 L16 14";
            case "Bem-estar" -> "M12 21 L3 12 Q0 8 4 4 Q8 1 12 6 Q16 1 20 4 Q24 8 21 12 Z M3 12 H8 L10 8 L13 15 L15 12 H21";
            case "Finanças" -> "M4 5 H20 V8 M4 5 Q2 5 2 8 V19 Q2 21 5 21 H21 V8 H5 Q2 8 2 7 M21 12 H15 Q12 12 12 15 Q12 18 15 18 H21 M16 15 H16.1";
            case "Sem categoria" -> "M4 4 H20 V20 H4 Z M8 9 H16 M8 14 H16";
            default -> "M12 2 C5 2 2 7 2 12 C2 18 7 22 12 22 Q16 22 15 18 Q14 15 18 15 Q23 15 22 10 Q21 2 12 2 M7 9 H7.1 M11 6 H11.1 M16 7 H16.1 M6 14 H6.1";
        };
        javafx.scene.shape.SVGPath icon = new javafx.scene.shape.SVGPath();
        icon.setContent(path); icon.setFill(javafx.scene.paint.Color.TRANSPARENT);
        icon.setStroke(javafx.scene.paint.Color.web(color)); icon.setStrokeWidth(1.8);
        icon.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        icon.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND);
        StackPane iconBox = new StackPane(icon);
        iconBox.setMinSize(44,44); iconBox.setPrefSize(44,44); iconBox.setMaxSize(44,44);
        iconBox.setStyle("-fx-background-color: " + color + "20; -fx-background-radius: 11;");
        return iconBox;
    }
    private Button categoryTile(String category,int count){
        StackPane iconBox=categoryIcon(category);
        Label title = label(tr(category), "category-title");
        Label total = label(count + (isEnglishUi() ? (count == 1 ? " template" : " templates") : (count == 1 ? " modelo" : " modelos")), "muted");
        javafx.scene.shape.SVGPath arrow = new javafx.scene.shape.SVGPath();
        arrow.setContent("M0 0 L5 5 L0 10"); arrow.setFill(javafx.scene.paint.Color.TRANSPARENT);
        arrow.getStyleClass().add("category-arrow"); arrow.setStrokeWidth(1.5);
        arrow.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND);
        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox footer = new HBox(8, total, spacer, arrow); footer.setAlignment(Pos.CENTER_LEFT);
        VBox graphic = new VBox(9, iconBox, title, footer); graphic.setAlignment(Pos.TOP_LEFT);
        Button tile = new Button(); tile.setGraphic(graphic); tile.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        tile.setAccessibleText(category + ", " + total.getText()); tile.getStyleClass().add("category-tile");
        tile.setAlignment(Pos.TOP_LEFT); tile.setMaxWidth(Double.MAX_VALUE);
        tile.setMinHeight(142); tile.setPrefHeight(142); tile.setMaxHeight(142);
        graphic.prefWidthProperty().bind(tile.widthProperty().subtract(34));
        return tile;
    }

    private final PersonalTemplates personalTemplates=new PersonalTemplates(AppSettings.directory().resolve("templates.properties"));
    private ComboBox<String> categoryField(String value){ComboBox<String> c=new ComboBox<>();c.getItems().add("Sem categoria");c.getItems().addAll(PlanningTemplates.CATEGORIES);c.setConverter(new javafx.util.StringConverter<String>() { public String toString(String v){return v==null?"":tr(v);} public String fromString(String v){return v;} });c.setValue(c.getItems().contains(value)?value:"Sem categoria");c.setMaxWidth(Double.MAX_VALUE);return c;}
    private List<PlanningTemplates.Template> availableTemplates(boolean forGoals,String category,String query,List<PlanningTemplates.Template> personal){
        var all=new LinkedHashSet<>(PlanningTemplates.inCategory(forGoals,category,"").stream().filter(t -> normalizeModel(t.name()+" "+t.category()+" "+t.description()+" "+tr(t.name())+" "+tr(t.category())+" "+tr(t.description())).contains(normalizeModel(query))).toList());String q=normalizeModel(query);for(var t:personal)if((t.period()!=null)==forGoals&&(category==null||category.equals(t.category()))&&normalizeModel(t.name()+" "+t.category()+" "+t.description()).contains(q))all.add(t);return new ArrayList<>(all);
    }
    private String normalizeModel(String s){return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).strip();}
    private void savePersonal(PlanningTemplates.Template t){try{personalTemplates.add(t);}catch(java.io.IOException ex){settingsError(new java.io.IOException("Atividade salva, mas o modelo pessoal não foi salvo: "+ex.getMessage(),ex));}}
    private void showTemplates(boolean forGoals) {
        if (forGoals ? !goalsWritable : !tasksWritable) return;
        List<PlanningTemplates.Template> personal; try{personal=personalTemplates.load();}catch(java.io.IOException ex){settingsError(ex);return;}
        Dialog<PlanningTemplates.Template> dialog = new Dialog<>();
        dialog.initOwner(root.getScene().getWindow()); dialog.setTitle(tr(forGoals ? "Modelos de objetivos" : "Modelos de tarefas"));
        DialogPane pane = dialog.getDialogPane(); pane.getStylesheets().setAll(themeSheets());
        pane.getButtonTypes().add(ButtonType.CANCEL); dialog.setResultConverter(button -> null);
        ((Button)pane.lookupButton(ButtonType.CANCEL)).setText(tr("Fechar"));
        ((Button)pane.lookupButton(ButtonType.CANCEL)).getStyleClass().add("secondary");
        VBox rows = new VBox(12); rows.setPadding(new Insets(2, 4, 4, 2)); rows.setFillWidth(true);
        TextField search = new TextField(); search.setPromptText(tr("Buscar modelo ou categoria...")); search.getStyleClass().add("template-search");
        String[] selected = {null};
        ScrollPane scroll = new ScrollPane(rows); scroll.setFitToWidth(true); scroll.setPrefViewportHeight(490); scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER); scroll.getStyleClass().addAll("workspace", "template-scroll");
        Runnable render = () -> {
            rows.getChildren().clear();
            boolean browsing = selected[0] == null && search.getText().isBlank();
            if (browsing) {
                rows.getChildren().add(label(tr("Quais são seus interesses?"), "section-title"));
                GridPane grid = new GridPane(); grid.setHgap(10); grid.setVgap(10);
                for (int i=0;i<2;i++) { ColumnConstraints c = new ColumnConstraints(); c.setPercentWidth(50); c.setHgrow(Priority.ALWAYS); c.setFillWidth(true); grid.getColumnConstraints().add(c); }
                int index = 0;
                for (String category : PlanningTemplates.CATEGORIES) {
                    int count = availableTemplates(forGoals,category,"",personal).size();
                    if (count == 0) continue;
                    Button tile = categoryTile(category, count);
                    tile.setOnAction(e -> { selected[0] = category; search.setText(""); search.fireEvent(new javafx.event.ActionEvent()); });
                    grid.add(tile,index%2,index/2); index++;
                }
                rows.getChildren().add(grid);
            } else {
                Button back = new Button(tr("‹ Todas as categorias")); back.getStyleClass().add("secondary");
                back.setOnAction(e -> { selected[0] = null; search.clear(); search.fireEvent(new javafx.event.ActionEvent()); });
                rows.getChildren().addAll(back, label(tr(selected[0] == null ? "Resultados da busca" : selected[0]), "section-title"));
                for (var template : availableTemplates(forGoals,selected[0],search.getText(),personal)) {
                    VBox card = panel(); card.setPadding(new Insets(12)); card.getStyleClass().add("planning-card");
                    Label description = label(personal.contains(template)?template.description():tr(template.description()), "muted"); description.setWrapText(true);
                    VBox info = new VBox(5, label(personal.contains(template)?template.name():tr(template.name()), "section-title"), label(tr(template.category())+(personal.contains(template)?" · "+tr("Meu modelo"):""), "muted"), description);
                    if (forGoals) info.getChildren().add(planningTag(template.target()+" pomodoros · "+tr(template.period().toString()), "muted"));
                    HBox.setHgrow(info, Priority.ALWAYS);
                    Button use = new Button(tr("Usar modelo")); use.getStyleClass().add("primary"); use.setOnAction(e -> { dialog.setResult(personal.contains(template)?template:new PlanningTemplates.Template(tr(template.name()),template.category(),tr(template.description()),template.target(),template.period())); dialog.close(); });
                    HBox line = new HBox(12, info, use); line.setAlignment(Pos.CENTER_LEFT); card.getChildren().add(line); rows.getChildren().add(card);
                }
                if (rows.getChildren().size()==2) rows.getChildren().add(label(tr("Nenhum modelo encontrado."), "muted"));
            }
            scroll.setVvalue(0);
        };
        search.setOnAction(e -> { render.run(); DialogMotion.enter(rows,200,6,1); }); search.textProperty().addListener((o,a,b) -> render.run()); render.run();
        VBox body = new VBox(12, label(tr("Explore seus interesses"), "heading"), label(tr("Escolha uma categoria. Nada é cadastrado sem sua confirmação."), "muted"), search, scroll);
        body.setPadding(new Insets(14)); body.setPrefWidth(760); body.setMinWidth(520); pane.setContent(body); dialog.setResizable(true);
        showThemedDialog(dialog).ifPresent(template -> { if (forGoals) editGoal(null, template); else editTask(null, template); });
    }

    private void goalsPage() {
        if (!goalsWritable) content.getChildren().add(label("Não foi possível ler os objetivos. O arquivo original foi preservado; edição desativada.", "muted"));
        HBox actions = new HBox(10); actions.setAlignment(Pos.CENTER_LEFT);
        TextField search = new TextField(goalSearch); search.setPromptText(tr("Buscar objetivo...")); HBox.setHgrow(search, Priority.ALWAYS);
        CheckBox archived = new CheckBox(tr("Arquivados")); archived.setSelected(showArchived);
        Button add = new Button(tr("+ Novo objetivo")); add.getStyleClass().add("primary"); add.setDisable(!goalsWritable);
        add.setOnAction(e -> editGoal(null));
        actions.getStyleClass().add("planning-toolbar"); actions.getChildren().addAll(search, archived, add);
        VBox list = new VBox(12);
        Runnable refresh = () -> renderGoals(list);
        search.textProperty().addListener((o, before, after) -> { goalSearch = after; refresh.run(); });
        archived.selectedProperty().addListener((o, before, after) -> { showArchived = after; refresh.run(); });
        content.getChildren().addAll(actions, list); refresh.run();
    }

    private void renderGoals(VBox list) {
        list.getChildren().clear();
        String query = goalSearch.strip().toLowerCase(Locale.ROOT);
        var filtered = goals.stream().filter(g -> g.archived() == showArchived)
            .filter(g -> (g.name() + " " + g.description()+" "+g.category()).toLowerCase(Locale.ROOT).contains(query)).toList();
        if (filtered.isEmpty()) {
            VBox empty = panel(); empty.setAlignment(Pos.CENTER); empty.setMinHeight(180);
            empty.getChildren().addAll(label(tr("Nenhum objetivo encontrado"), "section-title"), label(showArchived ? "Os objetivos arquivados aparecerão aqui." : "Crie um objetivo ou altere sua busca.", "muted"));
            list.getChildren().add(empty); return;
        }
        for (var g : filtered) {
            VBox card = panel(); card.getStyleClass().add("planning-card"); card.setPadding(new Insets(14,16,14,16));
            HBox header = new HBox(10); header.setAlignment(Pos.CENTER_LEFT);
            Label title = label(g.name(), "goal-name"); title.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(title, Priority.ALWAYS);
            Button edit = new Button(tr("Editar")); edit.getStyleClass().add("secondary"); edit.setDisable(!goalsWritable); edit.setOnAction(e -> editGoal(g));
            Button archive = new Button(tr(g.archived() ? "Restaurar" : "Arquivar")); archive.getStyleClass().add("secondary"); archive.setDisable(!goalsWritable);
            archive.setOnAction(e -> {
                var next = new ArrayList<>(goals);
                next.set(next.indexOf(g), g.archive(!g.archived()));
                if (commitGoals(next)) CardAnimations.leave(card, () -> { if (list.getScene()!=null) showPage("Objetivos"); });
            });
            header.getChildren().addAll(categoryIcon(g.category()), title, edit, archive);
            card.getChildren().addAll(header,planningTag(g.category(),"muted"));
            if (!g.description().isBlank()) card.getChildren().add(label(g.description(), "muted"));
            card.getChildren().add(goalProgress(g));
            Button past=new Button(tr("Consultar meta anterior")); past.getStyleClass().add("secondary"); past.setOnAction(e->showPastGoal(g)); card.getChildren().add(past);
            card.getChildren().add(label(formatMinutes(g.target() * 50L) + " de foco por período, considerando sessões de 50 minutos", "muted"));
            list.getChildren().add(card);
            CardAnimations.enter(card, list.getChildren().size()-1);
        }
    }

    private boolean commitGoals(List<GoalStore.Goal> next) {
        if (!goalsWritable) return false;
        try { goalStore.save(next); goals.clear(); goals.addAll(next); return true; }
        catch (java.io.IOException ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR, "Não foi possível salvar os objetivos: " + ex.getMessage(), ButtonType.OK);
            alert.initOwner(root.getScene().getWindow()); showThemedDialog(alert); return false;
        }
    }

    private void editGoal(GoalStore.Goal existing) { editGoal(existing, null); }
    private void editGoal(GoalStore.Goal existing, PlanningTemplates.Template template) {
        Dialog<ButtonType> dialog = new Dialog<>(); dialog.initOwner(root.getScene().getWindow());
        dialog.setTitle(tr(existing == null ? "Novo objetivo" : "Editar objetivo"));
        DialogPane pane = dialog.getDialogPane(); pane.getStylesheets().setAll(themeSheets());
        ButtonType save = new ButtonType(tr("Salvar"), ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(save, ButtonType.CANCEL);
        styleEditorButtons(dialog, pane, save);
        TextField name = new TextField(existing == null ? (template == null ? "" : template.name()) : existing.name()); name.setPromptText(tr("Ex.: Estudar inglês"));
        TextArea description = new TextArea(existing == null ? (template == null ? "" : template.description()) : existing.description()); description.setPrefRowCount(3); description.setWrapText(true);
        Spinner<Integer> target = new Spinner<>(1, 200, existing == null ? (template == null ? 15 : template.target()) : existing.target());
        ComboBox<GoalStore.Period> period=new ComboBox<>(); period.getItems().setAll(GoalStore.Period.values());period.setConverter(new javafx.util.StringConverter<GoalStore.Period>() { public String toString(GoalStore.Period v){return v==null?"":tr(v.toString());} public GoalStore.Period fromString(String v){return null;} }); period.setValue(existing==null?(template==null?GoalStore.Period.WEEKLY:template.period()):existing.period());
        ComboBox<String> category=categoryField(existing!=null?existing.category():template!=null?template.category():"Sem categoria");
        CheckBox remember=new CheckBox(tr("Salvar também em modelos opcionais"));
        Label estimate = label("", "muted");
        Runnable update = () -> estimate.setText(formatMinutes(target.getValue() * 50L) + " de dedicação por período");
        target.valueProperty().addListener((o, a, b) -> update.run()); update.run();
        VBox fields = new VBox(10, label(tr("Nome"), "section-title"), name, label(tr("Descrição (opcional)"), "muted"), description,label(tr("Categoria"), "section-title"),category, label(tr("Recorrência"), "section-title"), period, label(tr("Pomodoros por período"), "section-title"), target, estimate,remember, label(tr("Alterações valem a partir de hoje; períodos anteriores mantêm a meta registrada."), "muted"));
        fields.setPrefWidth(510); fields.setPadding(new Insets(15)); editorContent(pane,fields);
        var saveNode = pane.lookupButton(save); saveNode.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(() -> name.getText().isBlank(), name.textProperty()));
        saveNode.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            String value = name.getText().strip();
            if (value.isEmpty() || value.length() > 120 || description.getText().length() > 2000) { estimate.setText("Informe um nome de até 120 caracteres e descrição de até 2000."); e.consume(); return; }
            var next = new ArrayList<>(goals);
            var goal = existing==null ? new GoalStore.Goal(UUID.randomUUID(),value,description.getText().strip(),target.getValue(),false,period.getValue(),List.of(new GoalStore.Revision(LocalDate.now(),target.getValue(),period.getValue()))) : existing.edit(value,description.getText().strip(),target.getValue(),period.getValue(),LocalDate.now());
            if(remember.isSelected()&&category.getValue().equals("Sem categoria")){estimate.setText("Escolha uma categoria para salvar o modelo.");e.consume();return;}
            goal=goal.withCategory(category.getValue());
            if (existing == null) next.add(goal); else next.set(next.indexOf(existing), goal);
            if (!commitGoals(next)) e.consume(); else if(remember.isSelected())savePersonal(new PlanningTemplates.Template(value,category.getValue(),description.getText().strip(),target.getValue(),period.getValue()));
        });
        if (showThemedDialog(dialog).orElse(ButtonType.CANCEL) == save) { if (existing == null) { showArchived = false; goalSearch = ""; } showPage("Objetivos"); }
    }

    private record GoalChoice(UUID id, String name) { @Override public String toString() { return name; } }
    private String goalName(UUID id) {
        if (id == null) return "Sem objetivo";
        return goals.stream().filter(g -> g.id().equals(id)).map(g -> g.name() + (g.archived() ? " (arquivado)" : "")).findFirst().orElse("Objetivo indisponível");
    }
    private boolean overdue(TaskStore.Task t) { return !t.done() && t.due() != null && t.due().isBefore(LocalDate.now()); }
    private boolean commitTasks(List<TaskStore.Task> next) {
        if (!tasksWritable) return false;
        try { taskStore.save(next); tasks.clear(); tasks.addAll(next); return true; }
        catch (java.io.IOException ex) { Alert a = new Alert(Alert.AlertType.ERROR, "Não foi possível salvar as tarefas: " + ex.getMessage()); a.initOwner(root.getScene().getWindow()); showThemedDialog(a); return false; }
    }
    private void tasksPage() {
        if (!tasksWritable) content.getChildren().add(label("Não foi possível ler as tarefas. Arquivo preservado; edição desativada.", "task-overdue"));
        HBox summary = new HBox(12);
        summary.getChildren().addAll(metric(tr("Pendentes"), new Label(Long.toString(tasks.stream().filter(t -> !t.done()).count()))), metric(tr("Concluídas"), new Label(Long.toString(tasks.stream().filter(TaskStore.Task::done).count()))), metric(tr("Atrasadas"), new Label(Long.toString(tasks.stream().filter(this::overdue).count()))));
        TextField search = new TextField(taskSearch); search.setPromptText(tr("Buscar tarefa ou objetivo...")); HBox.setHgrow(search, javafx.scene.layout.Priority.ALWAYS);
        ComboBox<String> filter = new ComboBox<>(); filter.getItems().addAll("Pendentes", "Concluídas", "Atrasadas", "Todas"); filter.setValue(taskFilter);
        Button add = new Button(tr("+ Nova tarefa")); add.getStyleClass().add("primary"); add.setDisable(!tasksWritable); add.setOnAction(e -> editTask(null, null, selectedTaskDate));
        HBox actions = new HBox(10, search, filter, add); actions.setAlignment(Pos.CENTER_LEFT); actions.getStyleClass().add("planning-toolbar");
        VBox list = new VBox(12);
        search.textProperty().addListener((o,a,b) -> { taskSearch=b; renderTasks(list); });
        filter.valueProperty().addListener((o,a,b) -> { taskFilter=b; renderTasks(list); });
        content.getChildren().addAll(summary, actions, taskCalendarPanel(() -> renderTasks(list), add), list); renderTasks(list);
    }
    private VBox taskCalendarPanel(Runnable refreshTasks, Button addButton) {
        VBox panel = panel();
        panel.getStyleClass().add("calendar-panel");
        Label title = label(tr("Planejamento futuro"), "section-title");
        Label hint = label(tr("Escolha um dia para visualizar tarefas com prazo ou criar uma nova tarefa já naquela data."), "muted");
        Label month = label("", "section-title");
        Label selected = label("", "muted");
        Button previous = new Button("‹"); previous.getStyleClass().add("secondary");
        Button next = new Button("›"); next.getStyleClass().add("secondary");
        Button today = new Button(tr("Hoje")); today.getStyleClass().add("secondary");
        Button clear = new Button(tr("Mostrar todas")); clear.getStyleClass().add("secondary");
        GridPane grid = new GridPane(); grid.getStyleClass().add("task-calendar-grid");
        grid.setHgap(6); grid.setVgap(6);
        for(int i=0;i<7;i++){ColumnConstraints cc=new ColumnConstraints();cc.setPercentWidth(100.0/7);cc.setHgrow(Priority.ALWAYS);grid.getColumnConstraints().add(cc);}
        Region topSpacer = new Region(); HBox.setHgrow(topSpacer, Priority.ALWAYS);
        HBox top = new HBox(10, title, topSpacer, selected); top.setAlignment(Pos.CENTER_LEFT);
        Region controlSpacer = new Region(); HBox.setHgrow(controlSpacer, Priority.ALWAYS);
        HBox controls = new HBox(8, previous, month, next, controlSpacer, today, clear); controls.setAlignment(Pos.CENTER_LEFT);
        final Runnable[] rerender = new Runnable[1];
        rerender[0] = () -> {
            month.setText(taskCalendarMonth.format(DateTimeFormatter.ofPattern(isEnglishUi()?"MMMM yyyy":"MMMM 'de' yyyy",uiLocale())));
            selected.setText(selectedTaskDate == null ? "Todas as tarefas" : "Prazo em " + selectedTaskDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            addButton.setText(selectedTaskDate == null ? "+ Nova tarefa" : "+ Nova tarefa em " + selectedTaskDate.format(DateTimeFormatter.ofPattern("dd/MM")));
            grid.getChildren().clear();
            String[] week = {"Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"};
            for (int c = 0; c < week.length; c++) {
                Label header = label(week[c], "muted"); header.getStyleClass().add("calendar-weekday");
                header.setMaxWidth(Double.MAX_VALUE); header.setAlignment(Pos.CENTER); grid.add(header, c, 0);
            }
            Map<LocalDate, Long> counts = tasks.stream().filter(t -> t.due() != null).collect(java.util.stream.Collectors.groupingBy(TaskStore.Task::due, java.util.stream.Collectors.counting()));
            LocalDate first = taskCalendarMonth.atDay(1);
            int startOffset = first.getDayOfWeek().getValue() % 7;
            int days = taskCalendarMonth.lengthOfMonth();
            LocalDate todayDate = LocalDate.now();
            for (int cell = 0; cell < 42; cell++) {
                int row = cell / 7 + 1, col = cell % 7;
                StackPane wrapper = new StackPane(); wrapper.setPrefSize(72, 54); wrapper.setMinSize(0, 54); GridPane.setHgrow(wrapper, Priority.ALWAYS);
                if (cell >= startOffset && cell < startOffset + days) {
                    LocalDate date = taskCalendarMonth.atDay(cell - startOffset + 1);
                    Button day = new Button(); day.getStyleClass().add("calendar-day"); day.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
                    VBox inside = new VBox(5); inside.setAlignment(Pos.CENTER);
                    Label dayNumber = new Label(Integer.toString(date.getDayOfMonth())); dayNumber.getStyleClass().add("calendar-day-number");
                    inside.getChildren().add(dayNumber);
                    long count = counts.getOrDefault(date, 0L);
                    if (count > 0) {
                        Label badge = new Label(count > 9 ? "9+" : Long.toString(count)); badge.getStyleClass().add("calendar-day-badge"); inside.getChildren().add(badge);
                    }
                    if (date.equals(todayDate)) day.getStyleClass().add("calendar-day-today");
                    if (date.equals(selectedTaskDate)) day.getStyleClass().add("calendar-day-selected");
                    if (count > 0) day.getStyleClass().add("calendar-day-has-tasks");
                    day.setGraphic(inside); day.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                    day.setOnAction(e -> { selectedTaskDate = date.equals(selectedTaskDate) ? null : date; refreshTasks.run(); rerender[0].run(); });
                    wrapper.getChildren().add(day);
                }
                grid.add(wrapper, col, row);
            }
        };
        previous.setOnAction(e -> { taskCalendarMonth = taskCalendarMonth.minusMonths(1); rerender[0].run(); });
        next.setOnAction(e -> { taskCalendarMonth = taskCalendarMonth.plusMonths(1); rerender[0].run(); });
        today.setOnAction(e -> { selectedTaskDate = LocalDate.now(); taskCalendarMonth = YearMonth.now(); refreshTasks.run(); rerender[0].run(); });
        clear.setOnAction(e -> { selectedTaskDate = null; refreshTasks.run(); rerender[0].run(); });
        VBox calendarBody = new VBox(10, hint, controls, grid);
        Button toggle = new Button(); toggle.getStyleClass().add("secondary");
        Runnable updateVisibility = () -> {
            calendarBody.setVisible(taskCalendarExpanded);
            calendarBody.setManaged(taskCalendarExpanded);
            toggle.setText(taskCalendarExpanded ? "⌃" : "⌄");
            toggle.setAccessibleText(taskCalendarExpanded ? "Recolher calendário" : "Expandir calendário");
            toggle.setTooltip(new Tooltip(toggle.getAccessibleText()));
        };
        toggle.setOnAction(e -> {
            taskCalendarExpanded = !taskCalendarExpanded;
            toggle.setText(taskCalendarExpanded ? "⌃" : "⌄");
            toggle.setAccessibleText(taskCalendarExpanded ? "Recolher calendário" : "Expandir calendário");
            toggle.setTooltip(new Tooltip(toggle.getAccessibleText()));
            CardAnimations.expand(calendarBody, taskCalendarExpanded);
        });
        top.getChildren().add(toggle);
        panel.getChildren().addAll(top, calendarBody);
        updateVisibility.run();
        rerender[0].run();
        return panel;
    }
    private void renderTasks(VBox list) {
        list.getChildren().clear(); String q = taskSearch.strip().toLowerCase(Locale.ROOT);
        var filtered = tasks.stream().filter(t -> switch(taskFilter) { case "Pendentes" -> !t.done(); case "Concluídas" -> t.done(); case "Atrasadas" -> overdue(t); default -> true; })
            .filter(t -> selectedTaskDate == null || Objects.equals(t.due(), selectedTaskDate))
            .filter(t -> (t.title()+" "+t.description()+" "+goalName(t.goalId())+" "+t.category()).toLowerCase(Locale.ROOT).contains(q))
            .sorted(Comparator.comparing(TaskStore.Task::done).thenComparing(TaskStore.Task::due, Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(TaskStore.Task::priority, Comparator.reverseOrder())).toList();
        if (filtered.isEmpty()) { VBox empty=panel(); empty.setAlignment(Pos.CENTER); empty.setMinHeight(160); empty.getChildren().addAll(label(tr("Nenhuma tarefa encontrada"), "section-title"),label("Crie uma tarefa ou altere os filtros.", "muted")); list.getChildren().add(empty); return; }
        for (var t : filtered) {
            VBox card=panel(); card.getStyleClass().addAll("planning-card", "task-priority-" + t.priority().name().toLowerCase(Locale.ROOT)); card.setPadding(new Insets(14,16,14,16)); HBox header=new HBox(10); header.setAlignment(Pos.CENTER_LEFT);
            CheckBox done=new CheckBox(); done.setSelected(t.done()); done.setDisable(!tasksWritable); done.setAccessibleText("Concluir ou reabrir " + t.title());
            done.setOnAction(e -> { var next=new ArrayList<>(tasks); next.set(next.indexOf(t), new TaskStore.Task(t.id(),t.title(),t.description(),t.goalId(),t.due(),t.priority(),done.isSelected(),t.category())); if(commitTasks(next)) CardAnimations.leave(card, () -> { if(list.getScene()!=null) showPage("Tarefas"); }); else done.setSelected(t.done()); });
            Label title=label(t.title(), "goal-name"); if(t.done()) title.getStyleClass().add("task-done"); title.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(title, javafx.scene.layout.Priority.ALWAYS);
            Button edit=new Button(tr("Editar")); edit.getStyleClass().add("secondary"); edit.setDisable(!tasksWritable); edit.setOnAction(e -> editTask(t));
            Button delete=new Button(tr("Excluir")); delete.getStyleClass().add("secondary"); delete.setDisable(!tasksWritable); delete.setOnAction(e -> { Alert a=new Alert(Alert.AlertType.CONFIRMATION,"Excluir a tarefa \""+t.title()+"\"?",ButtonType.YES,ButtonType.NO); a.initOwner(root.getScene().getWindow()); if(showThemedDialog(a).orElse(ButtonType.NO)==ButtonType.YES) { var next=new ArrayList<>(tasks); next.remove(t); if(commitTasks(next)) CardAnimations.leave(card, () -> { if(list.getScene()!=null) showPage("Tarefas"); }); } });
            header.getChildren().addAll(done,categoryIcon(t.category()),title,edit,delete); card.getChildren().add(header);
            if(!t.description().isBlank()) card.getChildren().add(label(t.description(),"muted"));
            String due=t.due()==null ? "Sem prazo" : t.due().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            FlowPane tags=new FlowPane(8,6, planningTag(t.category(),"muted"),planningTag(goalName(t.goalId()),"muted"),planningTag("Prioridade: "+t.priority().name().toLowerCase(Locale.ROOT),t.priority()==TaskStore.Priority.ALTA ? "task-overdue":"muted"),planningTag((overdue(t)?"Atrasada · ":"")+due,overdue(t)?"task-overdue":"muted"), planningTag(sessions.stream().filter(x -> t.id().equals(x.taskId())).count() + " pomodoros", "muted")); tags.setAlignment(Pos.CENTER_LEFT);
            card.getChildren().add(tags); list.getChildren().add(card); CardAnimations.enter(card, list.getChildren().size()-1);
        }
    }
    private void editTask(TaskStore.Task existing) { editTask(existing, null); }
    private void editTask(TaskStore.Task existing, PlanningTemplates.Template template) { editTask(existing, template, null); }
    private void editTask(TaskStore.Task existing, PlanningTemplates.Template template, LocalDate suggestedDue) {
        Dialog<ButtonType> dialog=new Dialog<>(); dialog.initOwner(root.getScene().getWindow()); dialog.setTitle(tr(existing==null?"Nova tarefa":"Editar tarefa"));
        DialogPane pane=dialog.getDialogPane(); pane.getStylesheets().setAll(themeSheets());
        ButtonType save=new ButtonType(tr("Salvar"),ButtonBar.ButtonData.OK_DONE); pane.getButtonTypes().addAll(save,ButtonType.CANCEL);
        styleEditorButtons(dialog, pane, save);
        TextField title=new TextField(existing==null?(template==null?"":template.name()):existing.title()); title.setPromptText(tr("Ex.: Revisar vocabulário"));
        TextArea desc=new TextArea(existing==null?(template==null?"":template.description()):existing.description()); desc.setPrefRowCount(3); desc.setWrapText(true);
        ComboBox<GoalChoice> goal=new ComboBox<>(); goal.getItems().add(new GoalChoice(null,"Sem objetivo"));
        for(var g:goals) if(!g.archived() || (existing!=null && g.id().equals(existing.goalId()))) goal.getItems().add(new GoalChoice(g.id(),goalName(g.id())));
        UUID current=existing==null?null:existing.goalId(); if(current!=null && goal.getItems().stream().noneMatch(g -> Objects.equals(g.id(),current))) goal.getItems().add(new GoalChoice(current,goalName(current)));
        goal.setValue(goal.getItems().stream().filter(g -> Objects.equals(g.id(),current)).findFirst().orElse(goal.getItems().get(0))); goal.setMaxWidth(Double.MAX_VALUE);
        ComboBox<String> category=categoryField(existing!=null?existing.category():template!=null?template.category():"Sem categoria"); CheckBox remember=new CheckBox(tr("Salvar também em modelos opcionais"));
        DatePicker due=new DatePicker(existing==null?suggestedDue:existing.due()); due.setEditable(false); due.setPromptText(tr("Selecionar data")); due.setMaxWidth(Double.MAX_VALUE); Button clear=new Button(tr("Sem prazo")); clear.getStyleClass().add("secondary"); clear.setOnAction(e -> due.setValue(null));
        ComboBox<TaskStore.Priority> priority=new ComboBox<>(); priority.getItems().addAll(TaskStore.Priority.values()); priority.setValue(existing==null?TaskStore.Priority.NORMAL:existing.priority()); priority.setMaxWidth(Double.MAX_VALUE);
        Label error=label("", "task-overdue"); error.managedProperty().bind(error.textProperty().isNotEmpty()); error.visibleProperty().bind(error.managedProperty()); VBox fields=new VBox(10,label(tr("Título"),"section-title"),title,label(tr("Descrição (opcional)"),"muted"),desc,label(tr("Categoria"),"section-title"),category,label(tr("Objetivo (opcional)"),"muted"),goal,label(tr("Prazo (opcional)"),"muted"),new HBox(8,due,clear),label(tr("Prioridade"),"muted"),priority,remember,error); fields.setPadding(new Insets(15)); fields.setPrefWidth(510); editorContent(pane,fields);
        pane.lookupButton(save).disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(() -> title.getText().isBlank(), title.textProperty()));
        pane.lookupButton(save).addEventFilter(javafx.event.ActionEvent.ACTION,e -> { String value=title.getText().strip(); if(value.isEmpty() || value.length()>120 || desc.getText().length()>2000) { error.setText("Título obrigatório, até 120 caracteres; descrição até 2000."); e.consume(); return; }
            if(remember.isSelected()&&category.getValue().equals("Sem categoria")){error.setText("Escolha uma categoria para salvar o modelo.");e.consume();return;}
            var task=new TaskStore.Task(existing==null?UUID.randomUUID():existing.id(),value,desc.getText().strip(),goal.getValue().id(),due.getValue(),priority.getValue(),existing!=null&&existing.done(),category.getValue()); var next=new ArrayList<>(tasks); if(existing==null) next.add(task); else next.set(next.indexOf(existing),task); if(!commitTasks(next)) e.consume(); else if(remember.isSelected())savePersonal(new PlanningTemplates.Template(value,category.getValue(),desc.getText().strip(),0,null)); });
        if(showThemedDialog(dialog).orElse(ButtonType.CANCEL)==save) { if(existing==null){taskFilter="Pendentes";taskSearch="";} showPage("Tarefas"); }
    }

    private void editorContent(DialogPane pane,VBox fields){
        ScrollPane scroll=new ScrollPane(fields);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);scroll.setPrefViewportWidth(510);scroll.setPrefViewportHeight(Math.min(650,javafx.stage.Screen.getPrimary().getVisualBounds().getHeight()-180));scroll.getStyleClass().add("workspace");pane.setContent(scroll);
    }
    private void styleEditorButtons(Dialog<ButtonType> dialog, DialogPane pane, ButtonType saveType) {
        pane.getStyleClass().add("editor-dialog");
        Button save = (Button) pane.lookupButton(saveType);
        Button cancel = (Button) pane.lookupButton(ButtonType.CANCEL);
        save.getStyleClass().add("primary");
        cancel.getStyleClass().add("secondary");
        cancel.setText(tr("Cancelar"));
        save.setMinWidth(108); cancel.setMinWidth(108);
        dialog.setOnShown(e -> {
            pane.applyCss();
            if (pane.lookup(".button-bar") instanceof ButtonBar bar) bar.setButtonOrder("CO");
        });
    }

    private VBox dashboardMetric(String name, Label value, String kind, String color) {
        VBox card=panel(); card.getStyleClass().add("dashboard-metric");
        card.setPadding(new Insets(14));card.setSpacing(9);card.setMinWidth(0);card.setPrefWidth(230);
        HBox.setHgrow(card,Priority.ALWAYS);
        String ink=preferences.light()?switch(kind){case "focus" -> "#6d28d9";case "clock" -> "#0369a1";case "flame" -> "#c2410c";default -> "#047857";}:color;
        var tile=new StackPane(settingsGlyph(kind,ink));
        tile.setMinSize(34,34);tile.setPrefSize(34,34);tile.setMaxSize(34,34);
        tile.setStyle("-fx-background-color: "+ink+"20; -fx-background-radius: 9;");
        var title=label(name,"muted");title.setMinWidth(0);HBox.setHgrow(title,Priority.ALWAYS);title.setMaxWidth(Double.MAX_VALUE);
        var header=new HBox(9,tile,title);header.setAlignment(Pos.CENTER_LEFT);
        value.getStyleClass().addAll("metric-value","dashboard-metric-value");
        value.setStyle("-fx-text-fill: "+ink+";");value.setMinWidth(0);value.setWrapText(true);
        card.getChildren().addAll(header,value);return card;
    }
    private VBox metric(String name, Label value) {
        if(value.getParent() instanceof Pane p) p.getChildren().remove(value);
        VBox box = panel(); box.setPrefWidth(230); HBox.setHgrow(box, Priority.ALWAYS);
        value.getStyleClass().remove("metric-value"); value.getStyleClass().add("metric-value"); box.getChildren().addAll(label(name, "muted"), value); return box;
    }
    private VBox panel() { VBox p = new VBox(12); p.getStyleClass().add("panel"); p.setPadding(new Insets(20)); return p; }
    private Label label(String text, String style) { Label l = new Label(text); l.getStyleClass().add(style); l.setWrapText(true); return l; }

    private StatisticsMetrics.Range statsRange=StatisticsMetrics.Range.DAY;
    private LocalDate statsDate=LocalDate.now();
    private VBox statisticsCard(String title,String kind,String color) {
        VBox card=dashboardQuickPanel(); card.getStyleClass().add("statistics-card");
        var glyph=new StackPane(settingsGlyph(kind,color));
        glyph.setMinSize(32,32);glyph.setPrefSize(32,32);glyph.setMaxSize(32,32);
        glyph.setStyle("-fx-background-color: "+color+"20; -fx-background-radius: 8;");
        var header=new HBox(9,glyph,label(title,"section-title")); header.setAlignment(Pos.CENTER_LEFT);
        card.getChildren().add(header);return card;
    }
    private VBox statisticsMetric(String name,long value,long prior,java.util.function.LongFunction<String> format,String kind,String color) {
        VBox card=dashboardMetric(name,DashboardMotion.counter(value,format),kind,color);
        long delta=value-prior;
        String change=delta==0?"Sem mudança":(delta>0?"↑ +":"↓ −")+format.apply(Math.abs(delta));
        var trend=label(change,"statistics-trend");
        trend.getStyleClass().add(delta>0?"statistics-up":delta<0?"statistics-down":"muted");
        var before=label("Antes: "+format.apply(prior),"muted"); before.getStyleClass().add("statistics-caption");
        var footer=new VBox(3,trend,before);card.getChildren().add(footer);
        Tooltip.install(footer,new Tooltip("Período anterior: "+format.apply(prior)+". Comparação pelo mesmo número de dias decorridos, limitada à duração do período anterior."));
        return card;
    }
    private void dashboardAnalytics(){
        if(!sessionsWritable){content.getChildren().add(label("Histórico indisponível; estatísticas não calculadas.","task-overdue"));return;}
        var today=LocalDate.now(); var zone=ZoneId.systemDefault();
        var periods=new FlowPane(5,6);periods.getStyleClass().add("dashboard-periods");periods.setAlignment(Pos.CENTER_LEFT);
        var group=new ToggleGroup();
        var periodButtons=new EnumMap<StatisticsMetrics.Range,ToggleButton>(StatisticsMetrics.Range.class);
        for(var option:StatisticsMetrics.Range.values()) {
            String caption=switch(option){case DAY -> "Hoje";case WEEK -> "Semana";case MONTH -> "Mês";case YEAR -> "Ano";case LAST_7 -> "7 dias";case LAST_30 -> "30 dias";};
            var toggle=new ToggleButton(caption);toggle.setToggleGroup(group);toggle.getStyleClass().add("dashboard-period");
            toggle.setAccessibleText(option.toString());Tooltip.install(toggle,new Tooltip(option.toString()));
            periodButtons.put(option,toggle);periods.getChildren().add(toggle);
        }
        periodButtons.get(statsRange).setSelected(true);
        var previous=new Button("‹");var next=new Button("›");var now=new Button("Atual");
        previous.setAccessibleText("Período anterior");next.setAccessibleText("Próximo período");now.setAccessibleText("Voltar ao período atual");
        Tooltip.install(previous,new Tooltip(tr("Período anterior")));Tooltip.install(next,new Tooltip(tr("Próximo período")));
        for(var button:List.of(previous,next,now))button.getStyleClass().add("dashboard-date-action");
        var periodLabel=label("","section-title");var results=new VBox(10);
        var controls=new FlowPane(8,8,previous,periodLabel,next,now);controls.setAlignment(Pos.CENTER_LEFT);
        var calendarHolder = new VBox();
        content.getChildren().addAll(periods,controls,results,calendarHolder);
        Runnable render=()->{
            results.getChildren().clear();var from=statsRange.start(statsDate);var end=statsRange.shift(from,1);var prior=statsRange.shift(from,-1);
            var until=end.isAfter(today.plusDays(1))?today.plusDays(1):end;
            // Compare the same number of elapsed days for an incomplete current period.
            var elapsed=java.time.temporal.ChronoUnit.DAYS.between(from,until);var candidate=prior.plusDays(elapsed);var priorEnd=!end.isAfter(today.plusDays(1))||candidate.isAfter(from)?from:candidate;
            var selected=StatisticsMetrics.between(sessions,from,until,zone);var old=StatisticsMetrics.between(sessions,prior,priorEnd,zone);
            var t=StatisticsMetrics.total(selected,zone);var p=StatisticsMetrics.total(old,zone);
            var fmt=DateTimeFormatter.ofPattern("dd/MM/yyyy");periodLabel.setText(statsRange==StatisticsMetrics.Range.DAY?from.format(fmt):from.format(fmt)+" — "+end.minusDays(1).format(fmt));next.setDisable(end.isAfter(today));
            var cards=dashboardResponsiveRow(3,570,
                statisticsMetric("Pomodoros",t.count(),p.count(),Long::toString,"focus","#a78bfa"),
                statisticsMetric("Tempo de foco",t.minutes(),p.minutes(),this::formatMinutes,"clock","#38bdf8"),
                statisticsMetric("Dias produtivos",t.activeDays(),p.activeDays(),Long::toString,"active-days","#4ade80"));
            results.getChildren().add(cards);
            Tooltip.install(cards,new Tooltip("Comparação com o período anterior: mesmo número de dias decorridos, limitado à duração do período anterior."));
            if(statsRange!=StatisticsMetrics.Range.DAY && !selected.isEmpty()){
                var activity=statisticsCard("Evolução do foco","clock",preferences.light()?"#0369a1":"#38bdf8");
                var axis=new javafx.scene.chart.CategoryAxis(); var values=new javafx.scene.chart.NumberAxis();
                values.setLabel("Min"); values.setMinorTickVisible(false); values.setForceZeroInRange(true);
                var chart=new javafx.scene.chart.BarChart<String,Number>(axis,values);
                chart.getStyleClass().add("statistics-chart");chart.setLegendVisible(false);chart.setAnimated(false);
                chart.setPrefHeight(235);chart.setMinHeight(220);chart.setVerticalGridLinesVisible(false);chart.setAlternativeRowFillVisible(false);chart.setCategoryGap(8);chart.setBarGap(2);
                var series=new javafx.scene.chart.XYChart.Series<String,Number>();
                if(statsRange==StatisticsMetrics.Range.YEAR){
                    for(int m=0;m<12;m++){
                        var a=from.plusMonths(m);var b=a.plusMonths(1);if(a.isAfter(today))break;
                        var monthly=StatisticsMetrics.total(StatisticsMetrics.between(selected,a,b,zone),zone);
                        var item=new javafx.scene.chart.XYChart.Data<String,Number>(a.format(DateTimeFormatter.ofPattern("MMM",uiLocale())),monthly.minutes());
                        String hint=a.format(DateTimeFormatter.ofPattern("MMMM yyyy",uiLocale()))+" · "+formatMinutes(monthly.minutes())+" · "+monthly.count()+" pomodoros";
                        item.nodeProperty().addListener((o,oldNode,node)->{if(node!=null)Tooltip.install(node,new Tooltip(hint));});series.getData().add(item);
                    }
                }else{
                    for(var d:DashboardMetrics.days(selected,until.minusDays(1),(int)elapsed,zone)){
                        var item=new javafx.scene.chart.XYChart.Data<String,Number>(d.date().format(DateTimeFormatter.ofPattern("dd/MM")),d.minutes());
                        item.nodeProperty().addListener((o,oldNode,node)->{if(node!=null)Tooltip.install(node,new Tooltip(d.date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" · "+formatMinutes(d.minutes())+" · "+d.count()+" pomodoros"));});series.getData().add(item);
                    }
                    if(elapsed>14)axis.setTickLabelRotation(-90);
                }
                chart.getData().add(series);DashboardMotion.bars(series);activity.getChildren().add(chart);results.getChildren().add(activity);
            }
            var ranking=statisticsCard("Dedicação por objetivo","target",preferences.light()?"#6d28d9":"#a78bfa");
            for(var g:StatisticsMetrics.groups(selected,goals)){
                double fraction=t.minutes()==0?0:(double)g.minutes()/t.minutes();
                String category=goals.stream().filter(goal->Objects.equals(goal.id(),g.id())).map(GoalStore.Goal::category).findFirst().orElse("Sem categoria");
                var name=dashboardQuickTitle(g.name());
                var amount=label(formatMinutes(g.minutes())+" · "+Math.round(100*fraction)+"%","muted");amount.setWrapText(false);
                var line=new HBox(8,name,amount);line.setAlignment(Pos.CENTER_LEFT);
                var bar=DashboardMotion.progress(fraction);bar.setMaxWidth(Double.MAX_VALUE);bar.getStyleClass().add("dashboard-quick-progress");
                var info=new VBox(5,line,bar);info.setMinWidth(0);HBox.setHgrow(info,Priority.ALWAYS);
                var row=new HBox(10,dashboardQuickIcon(category),info);row.setAlignment(Pos.CENTER_LEFT);row.getStyleClass().add("dashboard-quick-row");
                Tooltip.install(row,new Tooltip(g.name()+" · "+g.count()+" pomodoros · "+formatMinutes(g.minutes())+" de foco"));
                ranking.getChildren().add(row);
            }
            if(selected.isEmpty())ranking.getChildren().add(dashboardEmpty("Nenhuma sessão no período.","focus"));
            results.getChildren().add(ranking);
            var compliance=statisticsCard("Metas atingidas","active-days",preferences.light()?"#047857":"#4ade80");
            var c=StatisticsMetrics.compliance(sessions,goals,from,end.isAfter(today)?today:end,zone);
            var pc=StatisticsMetrics.compliance(sessions,goals,prior,priorEnd.isAfter(today)?today:priorEnd,zone);
            if(!goalsWritable || c.periods()==0){
                compliance.getChildren().add(dashboardEmpty(!goalsWritable?"Objetivos indisponíveis":"Nenhuma meta encerrada no período.","target"));
            }else{
                double fraction=(double)c.achieved()/c.periods();
                var percent=DashboardMotion.counter(Math.round(100*fraction),n->n+"%");percent.getStyleClass().add("statistics-goal-rate");
                var amount=label(c.achieved()+" de "+c.periods()+" metas","muted");
                var spacer=new Region();HBox.setHgrow(spacer,Priority.ALWAYS);
                var rate=new HBox(10,percent,spacer,amount);rate.setAlignment(Pos.CENTER_LEFT);
                var bar=DashboardMotion.progress(fraction);bar.setMaxWidth(Double.MAX_VALUE);bar.getStyleClass().add("dashboard-quick-progress");
                compliance.getChildren().addAll(rate,bar);
            }
            if(goalsWritable && pc.periods()>0)compliance.getChildren().add(label("Anterior: "+pc.achieved()+" de "+pc.periods()+" metas · "+Math.round(100.0*pc.achieved()/pc.periods())+"%","muted"));
            Tooltip.install(compliance,new Tooltip("Somente períodos completos de objetivos ativos, com meta conhecida e sem alteração no período. Arquivamentos antigos não têm data registrada."));
            results.getChildren().add(compliance);
            calendarHolder.getChildren().setAll(consistencyCalendar(statsDate.getYear(),today,zone));
            for (var section : results.getChildren()) DashboardMotion.reveal(section,180);
            DashboardMotion.reveal(calendarHolder.getChildren().get(0),280);
        };
        periodButtons.forEach((option,toggle)->toggle.setOnAction(e->{
            toggle.setSelected(true);
            if(statsRange!=option){statsRange=option;statsDate=LocalDate.now();render.run();}
        }));previous.setOnAction(e->{statsDate=statsRange.anchor(statsRange.shift(statsRange.start(statsDate),-1));render.run();});next.setOnAction(e->{var candidateDate=statsRange.anchor(statsRange.shift(statsRange.start(statsDate),1));statsDate=candidateDate.isAfter(today)?today:candidateDate;render.run();});now.setOnAction(e->{statsDate=LocalDate.now();render.run();});render.run();
    }
    private VBox consistencyCalendar(int year,LocalDate today,ZoneId zone){
        var box=panel(); box.getStyleClass().add("consistency-card");
        var yearLabel=label(Integer.toString(year),"muted");
        var heading=new HBox(10,label(tr("Consistência"),"section-title"),new Region(),yearLabel);
        HBox.setHgrow(heading.getChildren().get(1),Priority.ALWAYS); heading.setAlignment(Pos.CENTER_LEFT);
        box.getChildren().add(heading);
        Tooltip.install(heading,new Tooltip("Cada bloco representa um dia. A intensidade da cor indica o tempo de foco. Clique para consultar os pomodoros."));
        var first=LocalDate.of(year,1,1);var end=first.plusYears(1);var grid=new GridPane();grid.setHgap(3);grid.setVgap(3);
        var days=DashboardMetrics.days(sessions,end.minusDays(1),(int)java.time.temporal.ChronoUnit.DAYS.between(first,end),zone);int offset=first.getDayOfWeek().getValue()-1;
        String[] palette = cosmicTheme ? (preferences.light() ? new String[]{"#eae8f5","#c9c0ed","#a291df","#7657c5","#523390"} : new String[]{"#29283f","#49406c","#6854a7","#a18ae6","#e1d1ff"}) : snowTheme ? (preferences.light() ? new String[]{"#e1edf3","#c1e1ef","#83c3e0","#3c92b8","#176785"} : new String[]{"#24384a","#315a74","#427fa1","#75b8db","#c8efff"}) : fireTheme ? (preferences.light() ? new String[]{"#fff0e5","#fecba1","#fb923c","#ea580c","#9a3412"} : new String[]{"#3a261f","#6c3520","#a04413","#ea580c","#ffd3a8"}) : switch (preferences.accent()) {
            case ROXO -> preferences.light() ? new String[]{"#eee9fc","#d6c4f9","#ad89ef","#8654ed","#6733c7"} : new String[]{"#303545","#534277","#7654b4","#9871e8","#c4a4ff"};
            case AZUL -> preferences.light() ? new String[]{"#e9eef7","#c2d8fd","#83b1f9","#3478f6","#1d4ed8"} : new String[]{"#303545","#294875","#3569b6","#5895f5","#a4c9ff"};
            case VERDE -> preferences.light() ? new String[]{"#e6eeeb","#b9e6d4","#72c9ab","#059669","#047857"} : new String[]{"#303545","#245448","#24836a","#39b995","#9ce8cc"};
        };
        int columns=(days.size()+offset+6)/7;
        grid.setAlignment(Pos.CENTER); grid.setPadding(new Insets(2));
        for(int i=0;i<columns;i++) grid.getColumnConstraints().add(new ColumnConstraints(12,12,12));
        var heatCells = new ArrayList<Region>();
        var allCells = new ArrayList<Region>();
        var detail=label("Selecione um dia", "muted"); detail.getStyleClass().add("consistency-detail");
        detail.setMinWidth(0); HBox.setHgrow(detail,Priority.ALWAYS);
        final Region[] selectedCell={null};
        String selectionColor=palette[preferences.light()?4:3];
        LocalDate anchor = year == today.getYear() ? today : statsDate;
        Region anchorCell = null;
        String selectedBorder=" -fx-border-color: "+selectionColor+"; -fx-border-width: 2; -fx-border-radius: 3;";
        for (int i=0;i<days.size();i++) {
            var d=days.get(i); int pos=i+offset;
            var cell=new Region(); cell.setMinSize(12,12);cell.setPrefSize(12,12);cell.setMaxSize(12,12); allCells.add(cell); cell.getStyleClass().add("consistency-day");
            int level=d.minutes()==0?0:d.minutes()<50?1:d.minutes()<100?2:d.minutes()<200?3:4;
            String color=d.date().isAfter(today)?(cosmicTheme?(preferences.light()?"#f5f3fb":"#16172b"):snowTheme?(preferences.light()?"#f1f8fb":"#142333"):(fireTheme?(preferences.light()?"#fff7f1":"#241711"):(preferences.light()?"#f1f3f7":"#171a23"))):palette[level];
            String baseStyle="-fx-background-color: "+color+"; -fx-background-radius: 3;";
            if(d.date().equals(today)) baseStyle += " -fx-border-color: "+selectionColor+"; -fx-border-width: 1; -fx-border-radius: 3;";
            cell.setUserData(baseStyle); cell.setStyle(baseStyle);
            String countText = d.count()==1 ? "1 pomodoro" : d.count()+" pomodoros";
            String detailText = d.date().isAfter(today) ? "Dia futuro · 0 pomodoros" : countText+" · "+formatMinutes(d.minutes());
            Tooltip.install(cell,new Tooltip(d.date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" · "+detailText));
            String dayDetail=d.date().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+" · "+detailText;
            Runnable selectDay=()->{
                if(selectedCell[0]!=null) selectedCell[0].setStyle((String)selectedCell[0].getUserData());
                selectedCell[0]=cell; cell.setStyle((String)cell.getUserData()+selectedBorder); detail.setText(dayDetail);
            };
            cell.setOnMouseClicked(e->{if(e.getButton()==javafx.scene.input.MouseButton.PRIMARY && e.isStillSincePress())selectDay.run();});
            if(d.date().equals(anchor)){anchorCell=cell;selectDay.run();}
            grid.add(cell,pos/7,pos%7+1);
            if(!d.date().isAfter(today) && level>0 && MotionSettings.decorative(MotionSettings.Effect.DASHBOARD)) {
                cell.setOpacity(0.25);
                heatCells.add(cell);
            }
            if(d.date().getDayOfMonth()==1){
                var month=label(d.date().format(DateTimeFormatter.ofPattern("MMM",uiLocale())),"muted");
                month.setWrapText(false); month.setMinWidth(0); month.setTextOverrun(OverrunStyle.CLIP);
                month.getStyleClass().add("consistency-month");
                int nextColumn=(pos+d.date().lengthOfMonth())/7;
                int span=Math.max(1,Math.min(columns-pos/7,nextColumn-pos/7));
                grid.add(month,pos/7,0,span,1);
            }
        }
        var scroll=new ScrollPane(grid); scroll.getStyleClass().add("consistency-scroll");
        scroll.setFitToWidth(true); scroll.setFitToHeight(false); scroll.setPannable(true);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER); scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setMinHeight(Region.USE_PREF_SIZE); scroll.setMaxHeight(Region.USE_PREF_SIZE);
        final Region initialAnchor=anchorCell;
        final double[] previousWidth={-1};
        final boolean[] positioned={false};
        javafx.beans.value.ChangeListener<javafx.geometry.Bounds> position = (o,a,b) -> {
            double viewport=b.getWidth();
            if(viewport<=0 || Math.abs(previousWidth[0]-viewport)<0.5)return;
            previousWidth[0]=viewport;
            double size=Math.max(10,Math.min(25,Math.floor((viewport-4-(columns-1)*grid.getHgap())/columns)));
            double needed=4+columns*size+(columns-1)*grid.getHgap();
            for(var constraint:grid.getColumnConstraints()){
                constraint.setMinWidth(size); constraint.setPrefWidth(size); constraint.setMaxWidth(size);
            }
            for(var cell:allCells){cell.setMinSize(size,size);cell.setPrefSize(size,size);cell.setMaxSize(size,size);}
            grid.setMinWidth(needed); grid.setPrefWidth(needed);
            // Leave space for the month labels and scrollbar only when needed.
            scroll.setPrefHeight(26+7*size+7*grid.getVgap()+(needed>viewport?18:0));
            Platform.runLater(()->{
                if(scroll.getScene()==null || initialAnchor==null || positioned[0])return;
                grid.applyCss();grid.layout();
                double width=grid.getLayoutBounds().getWidth(), visible=scroll.getViewportBounds().getWidth();
                if(width>visible && visible>0){
                    double center=initialAnchor.getBoundsInParent().getMinX()+initialAnchor.getWidth()/2;
                    scroll.setHvalue(Math.max(0,Math.min(1,(center-visible/2)/(width-visible))));
                }
                positioned[0]=visible>0;
            });
        };
        scroll.setPrefHeight(26+7*12+7*grid.getVgap()+18);
        scroll.viewportBoundsProperty().addListener(position);
        // Wait for the first visible, laid-out frame and the automatic horizontal positioning.
        // Register cell effects only afterwards so the opening animation is not consumed off-screen.
        Platform.runLater(() -> {
            if (scroll.getScene() == null) return;
            scroll.applyCss(); scroll.layout(); grid.layout();
            position.changed(null, null, scroll.getViewportBounds());
            if (heatCells.isEmpty()) return;
            ViewportMotion.once(scroll, () -> MotionSettings.decorative(MotionSettings.Effect.DASHBOARD), () -> {
                var settle = new PauseTransition(Duration.millis(250));
                settle.setOnFinished(e -> {
                    if (scroll.getScene() == null) return;
                    for (var cell : heatCells) DashboardMotion.heatCell(cell, GridPane.getColumnIndex(cell), GridPane.getRowIndex(cell)-1);
                });
                scroll.sceneProperty().addListener((o,a,b) -> { if (b == null) settle.stop(); });
                settle.play();
            }, () -> heatCells.forEach(cell -> cell.setOpacity(1)));
        });
        var legend = new HBox(6);
        legend.setAlignment(Pos.CENTER_RIGHT);
        legend.getChildren().add(label(tr("Menos"), "muted"));
        for (int i = 0; i < palette.length; i++) {
            var dot = new Region();
            dot.setMinSize(10,10); dot.setPrefSize(10,10); dot.setMaxSize(10,10);
            dot.setStyle("-fx-background-color: "+palette[i]+"; -fx-background-radius: 2;");
            legend.getChildren().add(dot);
        }
        legend.getChildren().add(label(tr("Mais"), "muted"));
        var footer=new FlowPane(12,6,detail,legend); footer.setAlignment(Pos.CENTER_LEFT);footer.setMinWidth(0);
        footer.widthProperty().addListener((o,a,b)->{
            double width=b.doubleValue();if(width<=0)return;
            double legendWidth=legend.prefWidth(-1);
            detail.setPrefWidth(Math.max(0,width>=420?width-legendWidth-12:width));
            detail.setMaxWidth(detail.getPrefWidth());
        });
        box.getChildren().addAll(scroll,footer);return box;
    }

    private String historyCategory(SessionStore.FocusSession session) {
        String taskCategory = tasks.stream().filter(t -> t.id().equals(session.taskId()))
            .map(TaskStore.Task::category).filter(c -> c != null && !c.isBlank() && !c.equals("Sem categoria"))
            .findFirst().orElse(null);
        if (taskCategory != null) return taskCategory;
        return goals.stream().filter(g -> g.id().equals(session.goalId()))
            .map(GoalStore.Goal::category).filter(c -> c != null && !c.isBlank())
            .findFirst().orElse("Sem categoria");
    }

    private void historyPage() {
        if (!sessionsWritable) content.getChildren().add(label(tr("Histórico indisponível. Arquivo original preservado."), "task-overdue"));
        ComboBox<String> period = new ComboBox<>();
        period.getItems().addAll("Todos", "Hoje", "Esta semana", "Este mês", "Este ano"); period.setValue("Todos");
        ComboBox<GoalChoice> goal = new ComboBox<>();
        goal.getItems().addAll(new GoalChoice(null, "Todos os objetivos"), new GoalChoice(null, "Sem objetivo"));
        Map<UUID,String> names = new LinkedHashMap<>();
        for (var x : sessions) if (x.goalId()!=null) names.put(x.goalId(), x.goalName());
        for (var g : goals) names.put(g.id(),g.name());
        names.forEach((id,name) -> goal.getItems().add(new GoalChoice(id,name))); goal.getSelectionModel().selectFirst();
        TextField search = new TextField(); search.setPromptText(tr("Buscar objetivo ou tarefa...")); HBox.setHgrow(search, Priority.ALWAYS);
        HBox filters = new HBox(10,period,goal,search);
        VBox rows = new VBox(10); Label summary = label("", "section-title");
        ComboBox<Integer> pageSize = new ComboBox<>();
        pageSize.getItems().setAll(10, 20, 50, 100); pageSize.setValue(20);
        Button previous = new Button(tr("‹ Anterior")), next = new Button(tr("Próxima ›"));
        previous.getStyleClass().add("secondary"); next.getStyleClass().add("secondary");
        Label pageInfo = label("", "muted"), rangeInfo = label("", "muted");
        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox pagination = new HBox(10, label(tr("Registros por página"), "muted"), pageSize, spacer, previous, pageInfo, next);
        pagination.setAlignment(Pos.CENTER_LEFT);
        int[] page = {0};
        java.util.concurrent.atomic.AtomicReference<List<SessionStore.FocusSession>> matches = new java.util.concurrent.atomic.AtomicReference<>(List.of());
        Runnable renderPage = () -> {
            var filtered = matches.get(); int size = pageSize.getValue();
            int pages = Math.max(1, (int)((filtered.size() + (long)size - 1) / size));
            page[0] = Math.max(0, Math.min(page[0], pages - 1));
            int from = page[0] * size, to = Math.min(filtered.size(), from + size);
            pageInfo.setText("Página " + (page[0]+1) + " de " + pages);
            rangeInfo.setText(filtered.isEmpty() ? "0 registros" : "Exibindo " + (from+1) + "–" + to + " de " + filtered.size() + " registros");
            previous.setDisable(page[0] == 0); next.setDisable(page[0] >= pages - 1);
            rows.getChildren().forEach(ViewportMotion::cancel);
            rows.getChildren().clear();
            if (filtered.isEmpty()) rows.getChildren().add(label(tr("Nenhuma sessão encontrada."), "muted"));
            var fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault());
            int animationIndex = 0;
            for (var x : filtered.subList(from, to)) {
                String category = historyCategory(x);
                VBox card = panel();
                VBox info = new VBox(5, label(x.goalName(),"section-title"), label(x.taskName()+" · "+x.minutes()+" min de foco", "muted"));
                HBox.setHgrow(info, Priority.ALWAYS);
                HBox header = new HBox(12, categoryIcon(category), info, planningTag(category,"muted"));
                header.setAlignment(Pos.CENTER_LEFT);
                card.getChildren().addAll(header,label("Início: "+fmt.format(x.startedAt())+"   |   Fim: "+fmt.format(x.completedAt()),"muted"));
                rows.getChildren().add(card);
                CardAnimations.enter(card, animationIndex++);
            }
        };
        Runnable render = () -> {
            LocalDate today = LocalDate.now(); String q = search.getText().strip().toLowerCase(Locale.ROOT);
            var filtered = sessions.stream().filter(x -> {
                LocalDate d = x.completedAt().atZone(ZoneId.systemDefault()).toLocalDate();
                return switch(period.getValue()) { case "Hoje" -> d.equals(today); case "Esta semana" -> weekSession(x); case "Este mês" -> YearMonth.from(d).equals(YearMonth.from(today)); case "Este ano" -> d.getYear()==today.getYear(); default -> true; };
            }).filter(x -> goal.getSelectionModel().getSelectedIndex()==0 || Objects.equals(x.goalId(),goal.getValue().id()))
              .filter(x -> (x.goalName()+" "+x.taskName()).toLowerCase(Locale.ROOT).contains(q))
              .sorted(Comparator.comparing(SessionStore.FocusSession::completedAt).reversed()).toList();
            summary.setText(filtered.size()+" pomodoros · "+formatMinutes(filtered.stream().mapToLong(SessionStore.FocusSession::minutes).sum()));
            matches.set(filtered); page[0] = 0; renderPage.run();
        };
        period.setOnAction(e -> render.run()); goal.setOnAction(e -> render.run()); search.textProperty().addListener((o,a,b)->render.run());
        previous.setOnAction(e -> { page[0]--; renderPage.run(); });
        next.setOnAction(e -> { page[0]++; renderPage.run(); });
        pageSize.setOnAction(e -> { page[0] = 0; renderPage.run(); });
        content.getChildren().addAll(filters,summary,pagination,rangeInfo,rows); render.run();
    }

    private boolean weekSession(SessionStore.FocusSession x) {
        LocalDate today = LocalDate.now();
        LocalDate monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate d = x.completedAt().atZone(ZoneId.systemDefault()).toLocalDate();
        return !d.isBefore(monday) && d.isBefore(monday.plusDays(7));
    }
    private List<SessionStore.FocusSession> periodSessions(GoalStore.Goal g, GoalStore.Revision r, LocalDate date) {
        LocalDate start=r.period().start(date), end=r.period().end(date);
        return sessions.stream().filter(x->g.id().equals(x.goalId())).filter(x->{ LocalDate d=x.completedAt().atZone(ZoneId.systemDefault()).toLocalDate(); return !d.isBefore(start)&&d.isBefore(end); }).toList();
    }
    private VBox goalProgress(GoalStore.Goal g) { return goalProgress(g,LocalDate.now()); }
    private VBox goalProgress(GoalStore.Goal g, LocalDate date) {
        var revision=g.at(date); if(revision.isEmpty()) return new VBox(label("Sem meta registrada nesta data.","muted"));
        var r=revision.get(); var records=periodSessions(g,r,date); long n=records.size();
        ProgressBar bar=new ProgressBar(0); bar.setMaxWidth(Double.MAX_VALUE); CardAnimations.progress(bar, Math.min(1.0,(double)n/r.target()));
        long mins=records.stream().mapToLong(SessionStore.FocusSession::minutes).sum();
        return new VBox(6,label(r.period()+" · "+n+" / "+r.target()+" pomodoros · "+formatMinutes(mins),"muted"),bar,label(Math.round(100.0*n/r.target())+"% · "+(n>=r.target()?"Meta atingida":"Faltam "+(r.target()-n)+" pomodoros"),"muted"));
    }
    private void showPastGoal(GoalStore.Goal g){
        Dialog<ButtonType> dialog=new Dialog<>(); dialog.initOwner(root.getScene().getWindow()); dialog.setTitle("Histórico de metas — "+g.name());
        DialogPane pane=dialog.getDialogPane(); pane.getStylesheets().setAll(themeSheets()); pane.getButtonTypes().add(ButtonType.CLOSE);
        DatePicker date=new DatePicker(LocalDate.now().minusDays(1)); VBox result=new VBox(8); Runnable refresh=()->{ result.getChildren().clear(); LocalDate d=date.getValue(); if(d==null||d.isAfter(LocalDate.now())){result.getChildren().add(label("Selecione uma data válida.","muted"));return;} result.getChildren().add(goalProgress(g,d)); g.at(d).ifPresent(r->result.getChildren().add(label("Período: "+r.period().start(d)+" a "+r.period().end(d).minusDays(1),"muted"))); }; date.valueProperty().addListener((o,a,b)->refresh.run()); refresh.run();
        VBox fields=new VBox(12,label(tr("Data de referência"),"section-title"),date,result,label("Meta vigente na data escolhida; sessões do período correspondente.","muted")); fields.setPadding(new Insets(15)); fields.setPrefWidth(470); pane.setContent(fields); showThemedDialog(dialog);
    }
    private void refreshMetrics() {
        LocalDate today = LocalDate.now();
        var daily = sessions.stream().filter(x -> x.completedAt().atZone(ZoneId.systemDefault()).toLocalDate().equals(today)).toList();
        sessionCount.setText(sessionsWritable ? Integer.toString(daily.size()) : "—");
        focusTime.setText(sessionsWritable ? formatMinutes(daily.stream().mapToLong(SessionStore.FocusSession::minutes).sum()) : "—");
        long total = 0, done = 0;
        for (var g : goals) if (!g.archived()) { var r=g.at(today); if(r.isPresent()){ total += r.get().target(); done += Math.min(r.get().target(),periodSessions(g,r.get(),today).size()); } }
        weeklyMetric.setText(!sessionsWritable || !goalsWritable || total == 0 ? "—" : Math.round(100.0 * done / total) + "%");
    }
    private boolean locked() { return waitingRemoteFinish || countdown.state() == FocusTimer.State.RUNNING || countdown.state() == FocusTimer.State.PAUSED; }
    private void refreshFocusChoices() {
        if (locked() || refreshingChoices) return;
        refreshingChoices = true;
        try {
            UUID old = focusGoal.getValue() == null ? null : focusGoal.getValue().id();
            focusGoal.getItems().clear(); focusGoal.getItems().add(new GoalChoice(null, "Sem objetivo"));
            for (var g : goals) if (!g.archived()) focusGoal.getItems().add(new GoalChoice(g.id(), g.name()));
            focusGoal.setValue(focusGoal.getItems().stream().filter(g -> Objects.equals(old,g.id())).findFirst().orElse(focusGoal.getItems().get(0)));
            refreshTaskChoices();
        } finally { refreshingChoices = false; }
    }
    private void refreshTaskChoices() {
        UUID old = focusTask.getValue() == null ? null : focusTask.getValue().id();
        UUID goal = focusGoal.getValue() == null ? null : focusGoal.getValue().id();
        focusTask.getItems().clear(); focusTask.getItems().add(new TaskChoice(null, "Sem tarefa"));
        for (var t : tasks) if (!t.done() && Objects.equals(goal,t.goalId())) focusTask.getItems().add(new TaskChoice(t.id(),t.title()));
        focusTask.setValue(focusTask.getItems().stream().filter(t -> Objects.equals(old,t.id())).findFirst().orElse(focusTask.getItems().get(0)));
    }
    private HBox focusCaption(String text, String kind, String color) {
        var icon = settingsGlyph(kind, color);
        icon.setScaleX(.72); icon.setScaleY(.72);
        var tile = new StackPane(icon);
        tile.getStyleClass().add("focus-icon-box");
        tile.setMinSize(24,24); tile.setPrefSize(24,24); tile.setMaxSize(24,24);
        Label caption = label(tr(text), "muted");
        focusCaptions.put(caption, text);
        var row = new HBox(8, tile, caption);
        row.getStyleClass().add("focus-caption");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
    private VBox focusFieldCard(String title, String kind, String color, javafx.scene.Node field) {
        VBox box = new VBox(8, focusCaption(title, kind, color), field);
        box.getStyleClass().addAll("focus-field", "focus-field-rich");
        return box;
    }
    private void focusActionButton(Button button, String kind, String color, boolean primary) {
        var icon = settingsGlyph(kind, color);
        icon.setScaleX(.68); icon.setScaleY(.68);
        button.setGraphic(icon);
        button.setGraphicTextGap(8);
        button.setContentDisplay(ContentDisplay.LEFT);
        button.getStyleClass().addAll("focus-action", primary ? "primary" : "secondary");
    }

    private void openDebug() {
        debugOpen = true;
        try {
            Dialog<ButtonType> login = new Dialog<>(); login.initOwner(window); login.setTitle("Acesso de desenvolvimento");
            PasswordField password = new PasswordField(); password.setPromptText("Senha");
            login.getDialogPane().setContent(new VBox(12, label("Modo debug", "section-title"), password));
            login.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            if (showThemedDialog(login).orElse(ButtonType.CANCEL) != ButtonType.OK) return;
            if (!"123".equals(password.getText())) { showThemedDialog(new Alert(Alert.AlertType.ERROR, "Senha incorreta.")); return; }
            showDebugPanel();
        } finally { debugOpen = false; }
    }
    private void showDebugPanel() {
        Dialog<ButtonType> dialog = new Dialog<>(); dialog.initOwner(window); dialog.initModality(javafx.stage.Modality.NONE); dialog.setTitle("FocusFlow · Debug");
        var pane = dialog.getDialogPane(); pane.getButtonTypes().add(ButtonType.CLOSE);
        VBox card = new VBox(14, label("Ferramentas locais de teste. Sessões aceleradas não entram no histórico.", "muted"));
        Label status = label("", "section-title");
        ComboBox<Integer> rate = new ComboBox<>(); rate.getItems().setAll(1, 2, 5, 10, 30, 60, 120); rate.setValue(1);
        Button toggle = new Button(tr("Iniciar / Pausar / Continuar")), finish = new Button(tr("Finalizar agora")), skip = new Button("Avançar 1 minuto"), last = new Button("Ir para últimos 5 segundos"), normal = new Button("Voltar à velocidade normal");
        Button notify = new Button(tr("Testar notificação")), alert = new Button("Testar aviso"), error = new Button("Testar erro"), confirmation = new Button("Testar confirmação"), refresh = new Button("Recarregar tela atual");
        Button welcome = new Button(updateText("Abrir tela inicial", "Open welcome screen"));
        boolean[] openWelcome = {false};
        welcome.setOnAction(e -> { openWelcome[0]=true; dialog.close(); });
        Runnable update = () -> { status.setText(clock.getText()+" · "+countdown.state()+" · "+debugClock.rate()+"x"); finish.setDisable(!locked()); skip.setDisable(!locked()); last.setDisable(!locked()); };
        rate.setOnAction(e -> { if (rate.getValue()!=null) { if (locked() && rate.getValue()!=1 && !markDebugInterval()) {rate.setValue(debugClock.rate());return;} debugClock.setRate(rate.getValue()); renderTimer(); update.run(); } });
        normal.setOnAction(e -> rate.setValue(1));
        toggle.setOnAction(e -> { if (countdown.state()==FocusTimer.State.READY) { debugStarting=true;try{start.fire();}finally{debugStarting=false;} } else if(markDebugInterval())start.fire(); renderTimer(); update.run(); });
        finish.setOnAction(e -> { if (locked() && markDebugInterval()) { finishInterval(); update.run(); } });
        skip.setOnAction(e -> debugAdvance(60));
        last.setOnAction(e -> debugAdvance(Math.max(0,countdown.seconds()-5)));
        notify.setOnAction(e -> notifyUser("Debug", "Notificação de teste do FocusFlow.", true));
        alert.setOnAction(e -> showThemedDialog(new Alert(Alert.AlertType.INFORMATION,"Aviso de teste.")));
        error.setOnAction(e -> showThemedDialog(new Alert(Alert.AlertType.ERROR,"Erro simulado. Nenhum dado foi alterado.")));
        confirmation.setOnAction(e -> confirm("Confirmação de teste","Nenhuma alteração será realizada.","Confirmar"));
        refresh.setOnAction(e -> showPage(currentPage));
        for (Button b : List.of(toggle,finish,skip,last,normal,notify,alert,error,confirmation,refresh,welcome)) b.getStyleClass().add("secondary");
        card.getChildren().addAll(status, settingsField("Velocidade do relógio (x)",rate,"clock"), new FlowPane(8,8,toggle,finish,skip,last,normal),new Separator(),label("Testes de interface", "section-title"),new FlowPane(8,8,notify,alert,error,confirmation,refresh,welcome));
        card.setPrefWidth(540); pane.setContent(card);
        Timeline monitor = new Timeline(new KeyFrame(Duration.millis(200),e->update.run())); monitor.setCycleCount(Animation.INDEFINITE); update.run(); monitor.play();
        try { showThemedDialog(dialog); } finally { monitor.stop(); debugClock.setRate(1); renderTimer(); }
        if (openWelcome[0]) showWelcome(true);
    }
    private void debugAdvance(long seconds) {
        if (!locked() || seconds<=0) return;
        if(!markDebugInterval())return;
        boolean paused = countdown.state()==FocusTimer.State.PAUSED;
        if (paused) countdown.start();
        debugClock.advance(seconds);
        if (countdown.poll()) finishInterval();
        else { if (paused) countdown.pause(); renderTimer(); }
    }

    private void refreshFocusLanguage() {
        focusCaptions.forEach((caption, key) -> caption.setText(tr(key)));
        focusGoal.setConverter(new javafx.util.StringConverter<GoalChoice>() {
            @Override public String toString(GoalChoice choice) { return choice == null ? "" : choice.id() == null ? tr("Sem objetivo") : choice.name(); }
            @Override public GoalChoice fromString(String value) { return focusGoal.getValue(); }
        });
        focusTask.setConverter(new javafx.util.StringConverter<TaskChoice>() {
            @Override public String toString(TaskChoice choice) { return choice == null ? "" : choice.id() == null ? tr("Sem tarefa") : choice.name(); }
            @Override public TaskChoice fromString(String value) { return focusTask.getValue(); }
        });
        reset.setText(tr("Reiniciar"));
        floatingEnabled.setText(tr("Mostrar contador flutuante no canto superior direito"));
        if (ticker != null) renderTimer();
    }
    private String focusGoalDisplay(UUID id) {
        if (id == null) return tr("Sem objetivo");
        return goals.stream().filter(g -> g.id().equals(id)).map(g -> g.name() + (g.archived() ? tr(" (arquivado)") : "")).findFirst().orElse(tr("Objetivo indisponível"));
    }
    private void configureTimer() {
        timer.getStyleClass().addAll("panel", "focus-panel"); timer.setPadding(new Insets(22));
        timer.setAlignment(Pos.CENTER); timer.setMaxWidth(820); timer.setFillWidth(true); timer.setSpacing(14);
        clock.getStyleClass().addAll("clock", "focus-clock"); timerState.getStyleClass().add("focus-status");
        activeLabel.getStyleClass().add("muted"); activeLabel.setWrapText(true); activeLabel.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        phaseLabel.getStyleClass().add("focus-phase");
        focusActionButton(start, "focus", "#ffffff", true);
        focusActionButton(reset, "reset", "#cbd5e1", false);
        focusActionButton(switchPhase, "rest", "#cbd5e1", false);
        start.setMinWidth(152); reset.setMinWidth(116);
        focusGoal.setMaxWidth(Double.MAX_VALUE); focusTask.setMaxWidth(Double.MAX_VALUE);
        focusGoal.setOnAction(e -> { if (!refreshingChoices) refreshTaskChoices(); });
        VBox goalField = focusFieldCard("Objetivo", "target", "#8b5cf6", focusGoal);
        VBox taskField = focusFieldCard("Tarefa (opcional)", "task", "#38bdf8", focusTask);
        goalField.setMinWidth(0); taskField.setMinWidth(0);
        goalField.setPrefWidth(300); taskField.setPrefWidth(300);
        HBox fields = new HBox(14,goalField,taskField); HBox.setHgrow(goalField,Priority.ALWAYS); HBox.setHgrow(taskField,Priority.ALWAYS);
        focusDuration.setPrefWidth(112); breakDuration.setPrefWidth(112);
        focusDuration.valueProperty().addListener((o,a,b) -> { if (!locked() && !resting) prepare(false); });
        breakDuration.valueProperty().addListener((o,a,b) -> { if (!locked() && resting) prepare(true); });
        VBox focusField = focusFieldCard("Foco · min", "focus", "#8b5cf6", focusDuration);
        VBox restField = focusFieldCard("Descanso · min", "rest", "#14b8a6", breakDuration);
        HBox durations = new HBox(18,focusField,restField); durations.setAlignment(Pos.CENTER);
        var track = new javafx.scene.shape.Circle(108); track.getStyleClass().add("focus-ring-track");
        timerFullRing.getStyleClass().add("focus-ring-progress");
        timerArc.setType(javafx.scene.shape.ArcType.OPEN); timerArc.getStyleClass().add("focus-ring-progress");
        // Arc bounds change with angle. Place all shapes in a fixed coordinate space.
        Pane ring = new Pane(track,timerFullRing,timerArc); ring.setMinSize(240,240); ring.setPrefSize(240,240); ring.setMaxSize(240,240);
        for (var shape : List.of(track,timerFullRing,timerArc)) { shape.setManaged(false); shape.setLayoutX(120); shape.setLayoutY(120); }
        VBox dialText = new VBox(3,phaseLabel,clock); dialText.setAlignment(Pos.CENTER);
        dialText.setMouseTransparent(true);
        timerDial.getStyleClass().add("focus-dial"); timerDial.setMinSize(240,240); timerDial.setPrefSize(240,240); timerDial.setMaxSize(240,240);
        timerDial.getChildren().addAll(ring,dialText);
        FlowPane buttons = new FlowPane(10,10,start,reset,switchPhase); buttons.setAlignment(Pos.CENTER);
        floatingEnabled.setDisable(!FloatingClock.isWindows());
        floatingEnabled.setOnAction(e -> renderTimer());
        var floatingIcon = settingsGlyph("floating", "#94a3b8");
        floatingIcon.setScaleX(.72); floatingIcon.setScaleY(.72);
        HBox floatingRow = new HBox(10, floatingIcon, floatingEnabled); floatingRow.getStyleClass().add("focus-floating"); floatingRow.setAlignment(Pos.CENTER);
        timer.getChildren().addAll(fields,durations,timerDial,timerState,activeLabel,buttons,new Separator(),floatingRow);
        ticker = new Timeline(new KeyFrame(Duration.millis(150), e -> tick())); ticker.setCycleCount(Animation.INDEFINITE);
        start.setOnAction(e -> {
            if (waitingRemoteFinish || !resting && !sessionsWritable) return;
            if (countdown.state() == FocusTimer.State.RUNNING) {
                if (countdown.pause()) { finishInterval(); return; }
                if(focusJournaled && !writeFocus("PAUSE","PAUSED")){countdown.start();renderTimer();return;}
                ticker.stop(); ringPulse.stop(); renderTimer(); return;
            }
            if (countdown.state() == FocusTimer.State.READY) {
                debugInterval = debugStarting || debugClock.rate() != 1;
                intervalId=UUID.randomUUID();intervalStarted=Instant.now();
                if (!resting) {
                    refreshFocusChoices();
                    sessionGoal = focusGoal.getValue() == null ? null : focusGoal.getValue().id();
                    sessionTask = focusTask.getValue() == null ? null : focusTask.getValue().id();
                    sessionMinutes = focusDuration.getValue();
                    sessionGoalName = focusGoal.getValue()==null?"Sem objetivo":focusGoal.getValue().name();
                    sessionTaskName = focusTask.getValue()==null?"Sem tarefa":focusTask.getValue().name();
                    sessionStarted = intervalStarted;
                }
                if(!debugInterval){if(!writeFocus("START","RUNNING"))return;focusJournaled=true;}
            }else if(focusJournaled&&!writeFocus("RESUME","RUNNING"))return;
            countdown.start(); ticker.play(); if(MotionSettings.decorative(MotionSettings.Effect.TIMER)) ringPulse.start(); renderTimer();
        });
        reset.setOnAction(e -> {
            if(waitingRemoteFinish)return;
            if (locked()) {
                if (countdown.poll()) { finishInterval(); return; }
                if (!confirm(tr("Reiniciar intervalo"), tr("O intervalo atual será descartado e não será contabilizado."), tr("Reiniciar"))) return;
                // A running interval may have finished while the confirmation was open.
                if (!locked()) return;
                if (countdown.poll()) { finishInterval(); return; }
                if(!cancelFocusJournal())return;
            }
            prepare(resting);
        });
        switchPhase.setOnAction(e -> { if (!locked()) prepare(!resting); });
        refreshFocusLanguage(); refreshFocusChoices(); prepare(false);
    }
    // Called on the JavaFX thread after reloading stores; the network integration will provide the measured offset.
    private void restoreActiveFocus(io.github.dcckaue.focusflow.core.FocusSnapshot snapshot,long offset)throws java.io.IOException {
        waitingRemoteFinish=false;
        if(snapshot==null)return;
        if(snapshot.phase()==io.github.dcckaue.focusflow.core.FocusSnapshot.Phase.FOCUS&&!sessionsWritable)throw new java.io.IOException("Histórico indisponível; não é seguro continuar o foco");
        resting=snapshot.phase()==io.github.dcckaue.focusflow.core.FocusSnapshot.Phase.REST;debugInterval=false;
        if(resting)breakDuration.getValueFactory().setValue(snapshot.durationMinutes());else focusDuration.getValueFactory().setValue(snapshot.durationMinutes());
        intervalId=snapshot.intervalId();intervalStarted=snapshot.startedAt();sessionStarted=intervalStarted;sessionMinutes=snapshot.durationMinutes();
        sessionGoal=snapshot.goalId();sessionTask=snapshot.taskId();sessionGoalName=snapshot.goalName();sessionTaskName=snapshot.taskName();
        if(!resting){
            var goalChoice=focusGoal.getItems().stream().filter(g->Objects.equals(g.id(),sessionGoal)).findFirst().orElse(null);
            if(goalChoice==null){goalChoice=new GoalChoice(sessionGoal,sessionGoalName);focusGoal.getItems().add(goalChoice);}focusGoal.setValue(goalChoice);
            var taskChoice=focusTask.getItems().stream().filter(t->Objects.equals(t.id(),sessionTask)).findFirst().orElse(null);
            if(taskChoice==null){taskChoice=new TaskChoice(sessionTask,sessionTaskName);focusTask.getItems().add(taskChoice);}focusTask.setValue(taskChoice);
        }
        countdown.restore(snapshot,Instant.now(),offset);focusJournaled=true;
        if(countdown.state()==FocusTimer.State.RUNNING){ticker.play();if(MotionSettings.decorative(MotionSettings.Effect.TIMER))ringPulse.start();}
        renderTimer();
    }
    // Snapshots use a monotonic remaining duration plus a UTC observation timestamp.
    private boolean writeFocus(String action,String state){
        try{
            Instant now=Instant.now();String payload=null;
            if(state!=null){
                Map<String,String> fields=new TreeMap<>();fields.put("intervalId",intervalId.toString());fields.put("phase",resting?"REST":"FOCUS");fields.put("state",state);fields.put("startedAt",intervalStarted.toString());fields.put("observedAt",now.toString());fields.put("remainingMillis",Long.toString(countdown.remainingMillis()));fields.put("durationMinutes",Integer.toString(resting?breakDuration.getValue():sessionMinutes));
                if(!resting){fields.put("goalId",Objects.toString(sessionGoal,""));fields.put("taskId",Objects.toString(sessionTask,""));fields.put("goalName",sessionGoalName);fields.put("taskName",sessionTaskName);}
                payload=EventChanges.json(fields);
            }
            LocalData.focusEvent(action,payload,now);
            if(payload!=null&&"RUNNING".equals(state))countdown.restore(io.github.dcckaue.focusflow.core.FocusSnapshot.from(SyncMaterializer.decode(payload)),Instant.now(),0);
            return true;
        }catch(java.io.IOException ex){notifyUser(tr("Falha no registro do intervalo"),ex.getMessage(),false);return false;}
    }
    private boolean cancelFocusJournal(){if(!focusJournaled)return true;if(!writeFocus("CANCEL",null))return false;focusJournaled=false;return true;}
    private boolean markDebugInterval(){if(!locked())return true;if(!cancelFocusJournal())return false;debugInterval=true;return true;}
    private void prepare(boolean isRest) {
        waitingRemoteFinish=false; ticker.stop(); ringPulse.stop(); resting = isRest; debugInterval = false;
        countdown.reset(resting ? breakDuration.getValue() : focusDuration.getValue());
        refreshFocusChoices(); renderTimer();
    }
    private void tick() { if(waitingRemoteFinish){if(System.nanoTime()>=nextFinishCheck)finishInterval();else renderTimer();}else if(countdown.poll())finishInterval();else renderTimer(); }
    private void finishInterval() {
        nextFinishCheck=System.nanoTime()+1_000_000_000L;
        if(focusJournaled){try{if(!LocalData.mayFinishFocus(intervalId)){waitingRemoteFinish=true;ringPulse.stop();renderTimer();return;}}catch(java.io.IOException ex){waitingRemoteFinish=true;renderTimer();return;}}
        waitingRemoteFinish=false;
        ticker.stop(); ringPulse.stop(); boolean wasRest = resting; boolean test = debugInterval;
        if (!wasRest && !test) {
            Instant ended = Instant.now();
            var entry = new SessionStore.FocusSession(intervalId, sessionGoal, sessionTask, sessionGoalName, sessionTaskName, sessionMinutes, sessionStarted, ended.isBefore(sessionStarted)?sessionStarted:ended);
            sessions.add(entry);
            while (true) {
                try { sessionStore.save(sessions,focusJournaled); focusJournaled=false; break; }
                catch (java.io.IOException ex) {
                    if(focusJournaled){try{if(!LocalData.mayFinishFocus(intervalId)){sessions.remove(entry);waitingRemoteFinish=true;ticker.play();renderTimer();return;}}catch(java.io.IOException ignored){}}
                    ButtonType retry = new ButtonType(tr("Tentar novamente"));
                    ButtonType cancel = new ButtonType(tr("Descartar registro"), ButtonBar.ButtonData.CANCEL_CLOSE);
                    Alert a = new Alert(Alert.AlertType.ERROR, tr("Não foi possível salvar a sessão: ") + ex.getMessage(), retry, cancel);
                    if (showThemedDialog(a).orElse(cancel) != retry) { if(!cancelFocusJournal())continue; sessions.remove(entry); prepare(false); refreshMetrics(); timerState.setText(tr("Sessão não salva.")); return; }
                }
            }
        }
        if(focusJournaled){while(!writeFocus("FINISH",null)){
            try{if(!LocalData.mayFinishFocus(intervalId)){waitingRemoteFinish=true;ticker.play();renderTimer();return;}}catch(java.io.IOException ignored){}
            if(confirm(tr("Registro do intervalo"),tr("Tentar salvar novamente? Cancelar permite descartar o intervalo."),tr("Tentar novamente")))continue;
            if(cancelFocusJournal())break;
        }focusJournaled=false;}
        prepare(!wasRest);
        if (currentPage.equals("Focus") && ViewportMotion.visible(timerDial)) timerMotion.completed();
        refreshMetrics();
        if (Set.of("Dashboard", PLANNING, "Histórico").contains(currentPage)) showPage(currentPage);
        if(wasRest ? notifications.rest() : notifications.focus()) notifyUser(tr(wasRest?"Descanso concluído":"Pomodoro concluído"),tr(wasRest?"Pronto para uma nova sessão.":(test ? "Sessão de teste não registrada." : "Sessão salva. Hora de descansar!")),true);
        if (!wasRest && MotionSettings.decorative(MotionSettings.Effect.TIMER)) confetti.play();
        timerState.setText(tr(test ? "Teste concluído — sem registro no histórico." : wasRest ? "Descanso concluído! Pronto para focar." : "Pomodoro concluído! Inicie seu descanso quando quiser."));
    }
    private void updateRing() {
        double fraction = Math.max(0, Math.min(1, countdown.progress()));
        timerFullRing.setVisible(fraction >= 0.999999);
        timerArc.setVisible(fraction > 0 && fraction < 0.999999);
        timerArc.setLength(-360 * fraction);
        timerDial.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("resting"), resting);
        timerDial.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("paused"), countdown.state()==FocusTimer.State.PAUSED);
    }
    private void renderTimer() {
        long remaining = countdown.seconds();
        clock.setText(String.format("%02d:%02d",remaining/60,remaining%60));
        updateRing();
        timerMotion.state(resting, countdown.state());
        phaseLabel.setText(tr(resting ? "Descanso" : "Sessão de foco"));
        start.setDisable(waitingRemoteFinish || !resting && !sessionsWritable);
        reset.setDisable(waitingRemoteFinish);
        start.setText(tr(switch(countdown.state()) { case RUNNING -> "Pausar"; case PAUSED -> "Continuar"; default -> resting ? "Iniciar descanso" : "Iniciar foco"; }));
        timerState.setText(tr(switch(countdown.state()) { case RUNNING -> resting ? "Descansando" : "Em foco"; case PAUSED -> "Pausado"; default -> "Pronto para começar"; }));
        if(waitingRemoteFinish){timerState.setText(tr("Aguardando conclusão ou resolução no dispositivo de origem"));start.setText(tr("Aguardando"));}
        activeLabel.setText(debugInterval && locked() ? tr("Sessão de teste · não será registrada") : resting ? tr("O descanso não conta como pomodoro.") : locked() ? (focusGoalDisplay(sessionGoal)+(sessionTask!=null && sessionTaskName!=null?" · "+sessionTaskName:"")) : tr("Cada sessão concluída conta como um pomodoro."));
        focusGoal.setDisable(locked() || resting); focusTask.setDisable(locked() || resting); focusDuration.setDisable(locked() || resting); breakDuration.setDisable(locked());
        switchPhase.setDisable(locked()); switchPhase.setText(tr(resting ? "Voltar ao foco" : "Ir para descanso"));
        floatingClock.update(floatingEnabled.isSelected() && locked(), clock.getText(), countdown.state()==FocusTimer.State.PAUSED ? "PAUSADO" : resting ? "DESCANSO" : "FOCO", countdown.progress(), effectiveAccent(), preferences.light());
    }
    private boolean confirm(String title,String message,String action) {
        Dialog<ButtonType> dialog=new Dialog<>(); dialog.initOwner(window); dialog.setTitle(title);
        DialogPane pane=dialog.getDialogPane(); pane.getStylesheets().setAll(themeSheets());
        ButtonType accept=new ButtonType(action,ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(ButtonType.CANCEL,accept); styleEditorButtons(dialog,pane,accept);
        Label description=label(message,"muted"); description.setWrapText(true); VBox body=new VBox(12,description); body.setPadding(new Insets(8));body.setPrefWidth(420);pane.setContent(body);
        ((Button)pane.lookupButton(accept)).setDefaultButton(false); ((Button)pane.lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        return showThemedDialog(dialog).orElse(ButtonType.CANCEL)==accept;
    }
    private boolean trayAvailable(){
        try { return java.awt.SystemTray.isSupported(); }
        catch(RuntimeException ex){return false;}
    }
    // The tray entry exists only while the user has explicitly hidden the main window.
    private boolean setupTray() {
        if(trayIcon!=null)return true;
        if(!notifications.tray() || !trayAvailable())return false;
        try {
            var systemTray=java.awt.SystemTray.getSystemTray();
            var size=systemTray.getTrayIconSize();
            var image=TrayIconArt.render(size.width,size.height,effectiveAccent());
            var menu=new java.awt.PopupMenu();
            var open=new java.awt.MenuItem("Abrir FocusFlow");var exit=new java.awt.MenuItem("Sair");
            menu.add(open);menu.addSeparator();menu.add(exit);
            open.addActionListener(e->Platform.runLater(this::restoreWindow));
            exit.addActionListener(e->Platform.runLater(this::requestExit));
            var icon=new java.awt.TrayIcon(image,"FocusFlow",menu);
            icon.setImageAutoSize(true);icon.addActionListener(e->Platform.runLater(this::restoreWindow));
            systemTray.add(icon);trayIcon=icon;return true;
        } catch(java.awt.AWTException|RuntimeException ex){return false;}
    }
    private void removeTray(){
        if(trayIcon!=null){java.awt.SystemTray.getSystemTray().remove(trayIcon);trayIcon=null;}
    }
    private void restoreWindow(){
        if(exiting)return;
        window.show();window.setIconified(false);window.toFront();window.requestFocus();
        removeTray();Platform.setImplicitExit(true);
    }
    private void shrinkToTray(){
        // Never hide a window if its restore icon could not be installed.
        if(!setupTray()){
            showThemedDialog(new Alert(Alert.AlertType.WARNING,"Não foi possível encolher o FocusFlow para a bandeja. A janela continuará aberta."));
            return;
        }
        Platform.setImplicitExit(false);window.hide();
    }
    private String exitMessage(){
        return locked()?"Existe um intervalo em andamento ou pausado. Ao sair, o intervalo não concluído será descartado.":"Deseja realmente fechar o FocusFlow?";
    }
    private void exitNow(){if(!cancelFocusJournal())return;exiting=true;Platform.exit();}
    private void requestWindowClose(){
        if(exiting||closePromptOpen)return;
        closePromptOpen=true;
        try {
            if(!notifications.tray() || !trayAvailable()){
                if(confirm("Sair do FocusFlow",exitMessage(),"Sair"))exitNow();
                return;
            }
            var dialog=new Dialog<ButtonType>();dialog.initOwner(window);dialog.setTitle(tr("Fechar FocusFlow"));
            var pane=dialog.getDialogPane();
            var leave=new ButtonType(tr("Sair"),ButtonBar.ButtonData.OTHER);
            var shrink=new ButtonType(tr("Encolher"),ButtonBar.ButtonData.OK_DONE);
            pane.getButtonTypes().addAll(ButtonType.CANCEL,leave,shrink);
            String message=locked()?"Encolher mantém o cronômetro em andamento ou pausado. Sair descarta o intervalo não concluído.":"Encolher mantém o FocusFlow na bandeja do Windows. Sair encerra o aplicativo.";
            var description=label(message,"muted");description.setWrapText(true);
            var body=new VBox(12,description);body.setPadding(new Insets(8));body.setPrefWidth(420);pane.setContent(body);
            var cancel=(Button)pane.lookupButton(ButtonType.CANCEL);cancel.setText(tr("Cancelar"));cancel.getStyleClass().add("secondary");
            var exitButton=(Button)pane.lookupButton(leave);exitButton.getStyleClass().add("secondary");
            var shrinkButton=(Button)pane.lookupButton(shrink);shrinkButton.getStyleClass().add("primary");
            shrinkButton.setDefaultButton(false);exitButton.setDefaultButton(false);cancel.setDefaultButton(true);
            var choice=showThemedDialog(dialog).orElse(ButtonType.CANCEL);
            if(choice==shrink)shrinkToTray();else if(choice==leave)exitNow();
        } finally {closePromptOpen=false;}
    }
    // Explicit Sair from the tray menu also asks for confirmation.
    private void requestExit(){
        if(exiting||closePromptOpen)return;
        closePromptOpen=true;
        try {restoreWindow();if(confirm("Sair do FocusFlow",exitMessage(),"Sair"))exitNow();}
        finally {closePromptOpen=false;}
    }
    private void notifyUser(String title,String message,boolean audible){
        notificationBanner.setText(title+" — "+message);notificationBanner.setManaged(true);notificationBanner.setVisible(true);DialogMotion.enter(notificationBanner,220,-8,1);bannerTimeout.playFromStart();
        desktopToast.show(title,message,effectiveAccent(),preferences.light(),MotionSettings.decorative(MotionSettings.Effect.DIALOGS));
        if(audible && notifications.sound())try{java.awt.Toolkit.getDefaultToolkit().beep();}catch(RuntimeException ignored){}
    }
    private void checkReminders(){
        LocalDate today=LocalDate.now();
        if(notifications.tasks() && tasksWritable && !today.equals(taskReminderDay)){
            long n=tasks.stream().filter(t->!t.done()&&t.due()!=null&&!t.due().isAfter(today)).count();
            if(n>0){taskReminderDay=today;notifyUser(tr("Tarefas pendentes"),n+tr(" tarefa(s) vencem hoje ou estão atrasadas."),false);}
        }
        if(notifications.goals() && goalsWritable && sessionsWritable && !today.equals(goalReminderDay)){
            long n=goals.stream().filter(g->!g.archived()).filter(g->g.at(today).map(r->!r.period().end(today).isAfter(today.plusDays(2))&&periodSessions(g,r,today).size()<r.target()).orElse(false)).count();
            if(n>0){goalReminderDay=today;notifyUser(tr("Metas próximas do vencimento"),n+tr(" objetivo(s) ainda precisam de dedicação."),false);}
        }
    }
    private javafx.scene.shape.SVGPath settingsGlyph(String kind, String color) {
        String path = switch(kind) {
            case "cosmic" -> "M12 2 L14 9 L21 12 L14 15 L12 22 L10 15 L3 12 L10 9 Z M20 2 V7 M17.5 4.5 H22.5 M4 19 V23 M2 21 H6";
            case "snowflake" -> "M12 2 V22 M3.34 7 L20.66 17 M3.34 17 L20.66 7 M8 4 L12 8 L16 4 M8 20 L12 16 L16 20 M3.2 11 L8.1 9 L7.4 4.2 M16.6 19.8 L15.9 15 L20.8 13 M3.2 13 L8.1 15 L7.4 19.8 M16.6 4.2 L15.9 9 L20.8 11";
            case "fun" -> "M3 15 L3 11 L6 11 L6 8 L9 8 L9 5 L15 5 L15 8 L18 8 L18 11 L21 11 L21 18 L18 18 L18 20 L6 20 L6 18 L3 18 Z M8 13 L8 14 M16 13 L16 14 M10 16 L14 16";
            case "appearance" -> "M12 3 C6 3 2 7 2 12 C2 17 6 21 11 21 L13 21 C15 21 16 19 15 17 C14 15 16 14 18 14 L20 14 C23 14 22 10 20 7 C18 4 15 3 12 3 M7 10 L7.1 10 M10 6.5 L10.1 6.5 M15 7 L15.1 7 M18 10 L18.1 10";
            case "motion" -> "M12 2 L14.5 9.5 L22 12 L14.5 14.5 L12 22 L9.5 14.5 L2 12 L9.5 9.5 Z M20 2 L20 6 M18 4 L22 4";
            case "bell" -> "M4 17 L6 14 L6 9 C6 5 8 3 12 3 C16 3 18 5 18 9 L18 14 L20 17 Z M10 21 L14 21";
            case "backup" -> "M3 6 C3 2 21 2 21 6 C21 10 3 10 3 6 Z M3 6 L3 18 C3 22 21 22 21 18 L21 6 M3 12 C3 16 21 16 21 12";
            case "reset" -> "M3 6 C3 2 21 2 21 6 C21 10 3 10 3 6 Z M3 6 L3 16 C3 19 8 20 11 19 M3 12 C3 14 7 15 11 15 M21 6 L21 10 M15 14 L15 10 L11 14 L15 14 M15 14 C20 11 24 17 20 21 C17 23 14 21 14 19";
            case "trash" -> "M3 6 L21 6 M9 6 L9 3 L15 3 L15 6 M6 6 L7 21 L17 21 L18 6 M10 10 L10 17 M14 10 L14 17";
            case "folder" -> "M2 6 L9 6 L11 9 L22 9 L20 20 L2 20 Z M2 6 L2 4 L9 4 L12 7 L20 7 L20 9";
            case "save" -> "M3 3 L17 3 L21 7 L21 21 L3 21 Z M7 3 L7 10 L16 10 L16 3 M7 21 L7 15 L17 15 L17 21";
            case "download" -> "M12 3 L12 16 M7 11 L12 16 L17 11 M4 17 L4 21 L20 21 L20 17";
            case "upload" -> "M12 17 L12 4 M7 9 L12 4 L17 9 M4 17 L4 21 L20 21 L20 17";
            case "clock" -> "M12 2 A10 10 0 1 1 11.99 2 M12 6 L12 12 L16 14";
            case "flame" -> "M12 2 C14 7 20 10 20 15 C20 19 16.5 22 12 22 C7.5 22 4 19 4 15 C4 11 7 8 9 6 C9 10 11 10 11 10 C13 7 12 2 12 2 Z M12 13 C10 16 9 17 9 18.5 C9 20.2 10.3 21.5 12 21.5 C13.7 21.5 15 20.2 15 18.5 C15 17 13 15 12 13 Z";
            case "active-days" -> "M4 5 L20 5 L20 21 L4 21 Z M8 3 L8 7 M16 3 L16 7 M4 10 L20 10 M8 15 L11 18 L16 13";
            case "target" -> "M12 4 A8 8 0 1 1 11.99 4 M12 8 A4 4 0 1 1 11.99 8 M12 10 L12.1 10";
            case "task" -> "M7 3 L17 3 L20 6 L20 21 L4 21 L4 3 Z M7 3 L7 8 L15 8 L15 3 M8 12 L16 12 M8 16 L13 16";
            case "focus" -> "M12 2 A10 10 0 1 1 11.99 2 M12 7 L12 12 L16 14 M12 2 L12 5";
            case "rest" -> "M7 4 L17 4 L18 9 L19 17 C19 19 17 21 15 21 L9 21 C7 21 5 19 5 17 L6 9 Z M8 9 L16 9 M9 13 L15 13";
            case "floating" -> "M3 5 L21 5 L21 17 L13 17 L9 21 L9 17 L3 17 Z M7 9 L17 9 M7 13 L14 13";
            case "info" -> "M12 3 A9 9 0 1 1 11.99 3 M12 10 L12 16 M12 7 L12.1 7";
            case "question" -> "M12 3 A9 9 0 1 1 11.99 3 M9.5 9.5 C9.8 7.8 11.1 7 12.5 7 C14.4 7 15.6 8.1 15.6 9.6 C15.6 12 13 12.2 13 14 M12 17 L12.1 17";
            case "warning" -> "M12 4 L20 19 L4 19 Z M12 9 L12 13 M12 16 L12.1 16";
            case "error" -> "M12 3 A9 9 0 1 1 11.99 3 M9 9 L15 15 M15 9 L9 15";
            default -> "M4 4 L20 4 L20 20 L4 20 Z M8 8 L16 8 M8 12 L16 12 M8 16 L13 16";
        };
        var icon=new javafx.scene.shape.SVGPath(); icon.setContent(path); icon.setFill(javafx.scene.paint.Color.TRANSPARENT); icon.setStroke(javafx.scene.paint.Color.web(color)); icon.setStrokeWidth(1.7); icon.setStrokeLineCap(javafx.scene.shape.StrokeLineCap.ROUND); icon.setStrokeLineJoin(javafx.scene.shape.StrokeLineJoin.ROUND); return icon;
    }
    private VBox settingsCard(String title,String description,String kind,String color) {
        VBox card=panel(); card.getStyleClass().add("settings-card");
        var tile=new StackPane(settingsGlyph(kind,color)); tile.setMinSize(44,44); tile.setPrefSize(44,44); tile.setMaxSize(44,44); tile.setStyle("-fx-background-color: "+color+"22; -fx-background-radius: 12;");
        var desc=label(tr(description),"muted"); desc.setWrapText(true);
        var heading=new VBox(4,label(tr(title),"section-title"),desc); HBox.setHgrow(heading,Priority.ALWAYS);
        var header=new HBox(12,tile,heading); header.setAlignment(Pos.CENTER_LEFT);
        card.getChildren().addAll(header,new Separator()); return card;
    }
    private void settingsButton(Button button,String kind,String color,boolean primary) {
        var icon=settingsGlyph(kind,color); icon.setScaleX(.72); icon.setScaleY(.72); button.setGraphic(icon); button.setGraphicTextGap(7); button.getStyleClass().addAll("settings-action",primary?"primary":"settings-outline"); button.setWrapText(true);
    }
    private HBox settingsField(String title,javafx.scene.Node field,String kind) {
        var row=new HBox(10,settingsGlyph(kind,"#94a3b8"),label(tr(title),"muted"),field); row.setAlignment(Pos.CENTER_LEFT); return row;
    }
    private void notificationPage(){
        VBox language = settingsCard(tr("Idioma"), "Português (Brasil) / English (US)", "motion", "#a78bfa");
        ComboBox<String> languages = new ComboBox<>();
        languages.getItems().setAll("Português (Brasil)", "English (US)");
        languages.getSelectionModel().select("en".equals(localPrefs.get("ui.language", "pt")) ? 1 : 0);
        languages.setOnAction(e -> {
            localPrefs.put("ui.language", languages.getSelectionModel().getSelectedIndex() == 1 ? "en" : "pt");
            try { localPrefs.flush(); } catch (java.util.prefs.BackingStoreException ex) { settingsError(ex); }
            navigation.forEach((key, button) -> button.setText(tr(key)));
            refreshFocusLanguage();
            showPage("Configurações");
        });
        language.getChildren().addAll(languages, label(updateText("Reabra o FocusFlow para atualizar todos os controles.", "Restart FocusFlow to refresh all controls."), "muted"));
        content.getChildren().add(language);
        generalSettings();
        VBox updates=settingsCard(updateText("Atualizações","Updates"),updateText("Versão instalada: ","Installed version: ")+GitHubUpdates.displayVersion(),"motion","#38bdf8");
        if(GitHubUpdates.development()){
            Label publicVersion=label(updateText("Versão pública: não consultada","Public version: not checked"),"muted");
            Button checkPublic=new Button(updateText("Consultar versão pública","Check public version"));checkPublic.getStyleClass().add("secondary");
            checkPublic.setOnAction(e->{
                checkPublic.setDisable(true);publicVersion.setText(updateText("Consultando GitHub...","Checking GitHub..."));
                Thread worker=new Thread(()->{
                    String version=null;boolean failed=false;
                    try{version=GitHubUpdates.latestPublicVersion();}catch(Exception ex){failed=true;}
                    final String found=version;final boolean error=failed;
                    Platform.runLater(()->{
                        if(exiting)return;
                        publicVersion.setText(error?updateText("Não foi possível consultar o GitHub.","Could not check GitHub."):found==null?updateText("Nenhuma release pública encontrada.","No public release found."):updateText("Última versão pública: ","Latest public version: ")+found);
                        checkPublic.setDisable(false);
                    });
                },"focusflow-dev-public-version");worker.setDaemon(true);worker.start();
            });
            updates.getChildren().addAll(label(updateText("Modo DEV · BUILD ","DEV mode · BUILD ")+GitHubUpdates.BUILD,"muted"),label(updateText("Atualizações locais pelo BAT. Instalação de releases públicas desativada neste ambiente.","Local updates via BAT. Public release installation disabled in this environment."),"muted"),publicVersion,checkPublic);
        }else{
            Button checkUpdate=new Button(updateText("Verificar atualizações","Check for updates"));checkUpdate.getStyleClass().add("secondary");checkUpdate.setOnAction(e->checkPublicRelease(true));
            updates.getChildren().addAll(label(updateText("Releases oficiais do GitHub. Verificação automática a cada 30 minutos.","Official GitHub releases. Automatic checks every 30 minutes."),"muted"),checkUpdate);
        }
        content.getChildren().add(updates);
        motionSettingsPage();
        VBox p=settingsCard(tr("Notificações e segundo plano"),tr("Lembretes, sons e execução na bandeja."),"bell","#d97706");
        CheckBox sound=new CheckBox(tr("Som ao terminar um intervalo")),focus=new CheckBox(tr("Notificar término do foco")),rest=new CheckBox(tr("Notificar término do descanso")),task=new CheckBox(tr("Lembrar tarefas vencidas ou com prazo hoje")),goal=new CheckBox(tr("Lembrar metas que vencem hoje ou amanhã")),tray=new CheckBox(tr("Permitir encolher para a bandeja ao fechar (X)"));
        sound.setSelected(notifications.sound());focus.setSelected(notifications.focus());rest.setSelected(notifications.rest());task.setSelected(notifications.tasks());goal.setSelected(notifications.goals());tray.setSelected(notifications.tray());
        var controls=List.of(sound,focus,rest,task,goal,tray);
        boolean[] syncing={false};
        Runnable autoSave=()->{
            if(syncing[0]||!notificationWritable)return;
            var next=new NotificationSettings.Options(sound.isSelected(),focus.isSelected(),rest.isSelected(),task.isSelected(),goal.isSelected(),tray.isSelected());
            try { notificationStore.save(next); notifications=next; checkReminders(); }
            catch(Exception ex){
                syncing[0]=true;
                try { sound.setSelected(notifications.sound()); focus.setSelected(notifications.focus()); rest.setSelected(notifications.rest()); task.setSelected(notifications.tasks()); goal.setSelected(notifications.goals()); tray.setSelected(notifications.tray()); }
                finally { syncing[0]=false; }
                settingsError(ex);
            }
        };
        for(var check:controls){check.setDisable(!notificationWritable);check.selectedProperty().addListener((o,a,b)->autoSave.run());}
        if(!trayAvailable()){tray.setDisable(true);tray.setTooltip(new Tooltip(tr("Bandeja do sistema indisponível neste computador.")));}
        p.getChildren().addAll(controls);
        if(!notificationWritable)p.getChildren().add(label(tr("Arquivo de preferências inválido. Preservado; salvamento bloqueado."),"muted"));content.getChildren().add(p);
    }
    private void motionSettingsPage(){
        VBox p=settingsCard(tr("Animações e desempenho"),tr("Personalize a fluidez da interface."),"motion","#a78bfa");
        ComboBox<MotionSettings.Level> level=new ComboBox<>(); level.getItems().setAll(MotionSettings.Level.values()); level.setValue(MotionSettings.level());
        level.setConverter(new javafx.util.StringConverter<MotionSettings.Level>() {
            @Override public String toString(MotionSettings.Level value) {
                if(value==null)return "";
                return switch(value){case DESATIVADA -> tr("Desativada");case REDUZIDA -> tr("Reduzida");case EQUILIBRADA -> tr("Equilibrada");case COMPLETA -> tr("Completa");};
            }
            @Override public MotionSettings.Level fromString(String value) {
                for(var item:MotionSettings.Level.values())if(toString(item).equals(value))return item;
                return level.getValue();
            }
        });
        p.getChildren().addAll(label(tr("Intensidade dos efeitos"),"muted"),level);
        var checks=new EnumMap<MotionSettings.Effect,CheckBox>(MotionSettings.Effect.class);
        String[] names={tr("Navegação e menu lateral"),tr("Botões e microinterações"),tr("Tarefas, objetivos e calendário"),tr("Cronômetro e efeitos de foco"),tr("Dashboard e gráficos"),tr("Modais e notificações")};
        for(var effect:MotionSettings.Effect.values()){CheckBox check=new CheckBox(tr(names[effect.ordinal()]));check.setSelected(MotionSettings.selected(effect));checks.put(effect,check);p.getChildren().add(check);}
        boolean[] syncing={false};
        var lastLevel=new javafx.beans.property.SimpleObjectProperty<MotionSettings.Level>(MotionSettings.level());
        var lastValues=new EnumMap<MotionSettings.Effect,Boolean>(MotionSettings.Effect.class);
        checks.forEach((k,v)->lastValues.put(k,v.isSelected()));
        Runnable autoSave=()->{
            if(syncing[0]||level.getValue()==null)return;
            var values=new EnumMap<MotionSettings.Effect,Boolean>(MotionSettings.Effect.class);
            checks.forEach((k,v)->values.put(k,v.isSelected()));
            try { MotionSettings.save(level.getValue(),values); }
            catch(Exception ex){
                syncing[0]=true;
                try { level.setValue(lastLevel.get()); checks.forEach((k,v)->v.setSelected(lastValues.get(k))); }
                finally { syncing[0]=false; }
                try { MotionSettings.save(lastLevel.get(),lastValues); } catch(Exception rollback){ex.addSuppressed(rollback);}
                settingsError(ex); return;
            }
            lastLevel.set(level.getValue());lastValues.putAll(values);
            if(!MotionSettings.decorative(MotionSettings.Effect.TIMER))ringPulse.stop();else if(countdown.state()==FocusTimer.State.RUNNING)ringPulse.start();
            timerMotion.refresh();renderTimer();
            snowEffect.configure(snowTheme,preferences.light(),snowMotion());
            fireEffect.configure(fireTheme,preferences.light(),snowMotion());
            cosmicEffect.configure(cosmicTheme,preferences.light(),snowMotion());
            refreshBrandClock();
        };
        level.valueProperty().addListener((o,a,b)->autoSave.run());
        checks.values().forEach(v->v.selectedProperty().addListener((o,a,b)->autoSave.run()));
        content.getChildren().add(p);
    }
    private String effectiveAccent() {
        if (cosmicTheme) return preferences.light()?"#6342ae":"#8260d5";
        if (snowTheme) return preferences.light()?"#176785":"#267ba0";
        if (fireTheme) return preferences.light()?"#b45309":"#f97316";
        return accentHex(preferences.accent());
    }
    private String accentHex(AppSettings.Accent accent) {
        return switch (accent.name().toLowerCase(Locale.ROOT)) {
            case "blue", "azul" -> "#3b82f6";
            case "green", "verde" -> "#10b981";
            case "pink", "rosa" -> "#ec4899";
            default -> "#8b5cf6";
        };
    }
    private javafx.scene.Node accentPicker(javafx.beans.property.ObjectProperty<AppSettings.Accent> selected) {
        HBox row = new HBox(10); row.setAlignment(Pos.CENTER_LEFT);
        List<StackPane> dots = new ArrayList<>();
        Runnable refresh = () -> {
            for (var dot : dots) {
                var accent = (AppSettings.Accent) dot.getUserData();
                boolean active = accent == selected.get();
                if (active) { if (!dot.getStyleClass().contains("selected")) dot.getStyleClass().add("selected"); }
                else dot.getStyleClass().remove("selected");
                if (!dot.getChildren().isEmpty() && dot.getChildren().get(0) instanceof Label check) check.setVisible(active);
            }
        };
        for (var accent : AppSettings.Accent.values()) {
            StackPane dot = new StackPane(); dot.setUserData(accent); dot.getStyleClass().add("theme-swatch");
            dot.setStyle("-fx-background-color: "+accentHex(accent)+";");
            dot.setMinSize(28,28); dot.setPrefSize(28,28); dot.setMaxSize(28,28);
            Label check = new Label("✓"); check.getStyleClass().add("theme-swatch-check"); check.setVisible(false);
            dot.getChildren().add(check);
            dot.setOnMouseClicked(e -> { selected.set(accent); refresh.run(); });
            dots.add(dot); row.getChildren().add(dot);
        }
        selected.addListener((o,a,b) -> refresh.run()); refresh.run();
        return row;
    }
    private String dialogKind(Alert.AlertType type) {
        return switch (type) {
            case ERROR -> "error";
            case WARNING -> "warning";
            case CONFIRMATION -> "question";
            case INFORMATION, NONE -> "info";
        };
    }
    private String dialogColor(Alert.AlertType type) {
        return switch (type) {
            case ERROR -> "#ef4444";
            case WARNING -> "#f59e0b";
            case CONFIRMATION -> effectiveAccent();
            case INFORMATION, NONE -> effectiveAccent();
        };
    }
    private void enrichAlert(Alert alert) {
        DialogPane pane = alert.getDialogPane();
        String title = alert.getTitle() == null || alert.getTitle().isBlank() ? tr("Mensagem") : alert.getTitle();
        String text = alert.getContentText() == null ? "" : alert.getContentText();
        alert.setHeaderText(null); alert.setGraphic(null);
        String color = dialogColor(alert.getAlertType());
        String kind = dialogKind(alert.getAlertType());
        StackPane tile = new StackPane(settingsGlyph(kind, color));
        tile.getStyleClass().add("dialog-icon-box");
        tile.setStyle("-fx-background-color: "+color+"22; -fx-background-radius: 14;");
        tile.setMinSize(44,44); tile.setPrefSize(44,44); tile.setMaxSize(44,44);
        Label heading = label(title, "section-title");
        Label message = label(text, "muted");
        message.setWrapText(true); message.setMaxWidth(420);
        VBox body = new VBox(12, message);
        body.setPadding(new Insets(4, 0, 8, 0));
        body.setPrefWidth(440);
        pane.setContent(body);

    }

    private List<String> themeSheets(){
        List<String> sheets=new ArrayList<>();
        sheets.add(getClass().getResource("/css/app.css").toExternalForm());
        if(preferences.light())sheets.add(getClass().getResource("/css/light.css").toExternalForm());
        sheets.add(getClass().getResource("/css/"+preferences.accent().name().toLowerCase(Locale.ROOT)+".css").toExternalForm());
        if(snowTheme) sheets.add(getClass().getResource(preferences.light()?"/css/snow-light.css":"/css/snow.css").toExternalForm());
        if(fireTheme) sheets.add(getClass().getResource(preferences.light()?"/css/fire-light.css":"/css/fire.css").toExternalForm());
        if(cosmicTheme) sheets.add(getClass().getResource(preferences.light()?"/css/cosmic-light.css":"/css/cosmic.css").toExternalForm());
        return sheets;
    }
    private <T> Optional<T> showThemedDialog(Dialog<T> dialog) {
        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().setAll(themeSheets());
        if (!pane.getStyleClass().contains("focusflow-dialog")) pane.getStyleClass().add("focusflow-dialog");
        if (dialog instanceof Alert alert) enrichAlert(alert);
        for (ButtonType type : pane.getButtonTypes()) {
            if (pane.lookupButton(type) instanceof Button button) {
                if(type==ButtonType.CANCEL)button.setText(tr("Cancelar"));
                else if(type==ButtonType.CLOSE)button.setText(tr("Fechar"));
                else if(type==ButtonType.YES)button.setText(updateText("Sim","Yes"));
                else if(type==ButtonType.NO)button.setText(updateText("Não","No"));
                if (!button.getStyleClass().contains("primary") && !button.getStyleClass().contains("secondary")) {
                    var data = type.getButtonData();
                    boolean accept = data == ButtonBar.ButtonData.OK_DONE || data == ButtonBar.ButtonData.YES || data == ButtonBar.ButtonData.APPLY || data == ButtonBar.ButtonData.FINISH;
                    button.getStyleClass().add(accept ? "primary" : "secondary");
                }
            }
        }
        String kind = dialog instanceof Alert alert ? dialogKind(alert.getAlertType()) : "file";
        String color = dialog instanceof Alert alert ? dialogColor(alert.getAlertType()) : effectiveAccent();
        ModernDialog.prepare(dialog, window, settingsGlyph(kind, color), color);
        return DialogMotion.show(dialog);
    }
    private void applyTheme(){
        window.getScene().getStylesheets().setAll(themeSheets());
        String bannerColor = cosmicTheme ? "#52398b" : snowTheme ? "#245c79" : fireTheme ? "#8a2f14" : "#493477";
        notificationBanner.setStyle("-fx-background-color: "+bannerColor+"; -fx-text-fill: white;");
        snowEffect.configure(snowTheme, preferences.light(), snowMotion());
        fireEffect.configure(fireTheme, preferences.light(), snowMotion());
        cosmicEffect.configure(cosmicTheme, preferences.light(), snowMotion());
        refreshBrandClock();
        slimePet.setTheme(cosmicTheme ? "cosmic" : fireTheme ? "fire" : snowTheme ? "snow" : "classic");
    }
    private void refreshBrandClock(){
        brandClock.configure(cosmicTheme?PixelClockArt.Theme.COSMIC:fireTheme?PixelClockArt.Theme.FIRE:snowTheme?PixelClockArt.Theme.SNOW:PixelClockArt.Theme.CLASSIC,
            MotionSettings.decorative(MotionSettings.Effect.NAVIGATION));
    }
    private boolean snowMotion(){return MotionSettings.level()==MotionSettings.Level.EQUILIBRADA || MotionSettings.level()==MotionSettings.Level.COMPLETA;}
    private void setElementalTheme(String theme) throws java.util.prefs.BackingStoreException {
        boolean nextSnow = "snow".equals(theme);
        boolean nextFire = "fire".equals(theme);
        boolean nextCosmic = "cosmic".equals(theme);
        localPrefs.putBoolean("elemental.snow", nextSnow);
        localPrefs.putBoolean("elemental.fire", nextFire);
        localPrefs.putBoolean("elemental.cosmic", nextCosmic);
        try { localPrefs.flush(); }
        catch(java.util.prefs.BackingStoreException ex){
            localPrefs.putBoolean("elemental.snow", snowTheme);
            localPrefs.putBoolean("elemental.fire", fireTheme);
            localPrefs.putBoolean("elemental.cosmic", cosmicTheme);
            throw ex;
        }
        snowTheme = nextSnow; fireTheme = nextFire; cosmicTheme=nextCosmic; applyTheme(); renderTimer();
    }
    private void elementalSettings(javafx.scene.Node accent){
        VBox card=settingsCard(tr("Temas elementais"),tr("Escolha a atmosfera do seu espaço de foco."),"snowflake","#38a6d1");
        ToggleGroup group=new ToggleGroup();
        ToggleButton classic=new ToggleButton(tr("Clássico"),settingsGlyph("appearance","#718ba0"));
        ToggleButton snow=new ToggleButton(tr("Neve"),settingsGlyph("snowflake","#55a9d3"));
        ToggleButton fire=new ToggleButton(tr("Fogo"),settingsGlyph("flame","#f97316"));
        ToggleButton cosmic=new ToggleButton(tr("Cósmico"),settingsGlyph("cosmic","#a78bfa"));
        for(var button:List.of(classic,snow,fire,cosmic)){
            button.getStyleClass().add("elemental-choice");button.setToggleGroup(group);button.setGraphicTextGap(10);
            button.setMaxWidth(Double.MAX_VALUE);HBox.setHgrow(button,Priority.ALWAYS);
        }
        group.selectToggle(cosmicTheme?cosmic:fireTheme?fire:(snowTheme?snow:classic));
        accent.setDisable((snowTheme||fireTheme||cosmicTheme)||!preferencesWritable);
        boolean[] syncing={false};
        group.selectedToggleProperty().addListener((o,a,b)->{
            if(syncing[0])return;
            if(b==null){syncing[0]=true;try{group.selectToggle(cosmicTheme?cosmic:fireTheme?fire:(snowTheme?snow:classic));}finally{syncing[0]=false;}return;}
            try {
                setElementalTheme(b==snow?"snow":b==fire?"fire":b==cosmic?"cosmic":"classic");
                accent.setDisable((snowTheme||fireTheme||cosmicTheme)||!preferencesWritable);
            }
            catch(Exception ex){syncing[0]=true;try{group.selectToggle(cosmicTheme?cosmic:fireTheme?fire:(snowTheme?snow:classic));}finally{syncing[0]=false;}settingsError(ex);}
        });
        GridPane themeGrid=new GridPane();themeGrid.setHgap(10);themeGrid.setVgap(10);
        for(int i=0;i<2;i++){var column=new ColumnConstraints();column.setPercentWidth(50);column.setHgrow(Priority.ALWAYS);column.setFillWidth(true);themeGrid.getColumnConstraints().add(column);}
        int index=0;for(var button:List.of(classic,snow,fire,cosmic)){button.setMinWidth(0);button.setPrefHeight(50);button.setMaxWidth(Double.MAX_VALUE);themeGrid.add(button,index%2,index/2);index++;}
        card.getChildren().add(themeGrid);content.getChildren().add(card);
    }
    private void settingsError(Exception ex){showThemedDialog(new Alert(Alert.AlertType.ERROR,tr("Não foi possível concluir: ")+ex.getMessage()));}
    private void saveGeneral(AppSettings.Options options)throws java.io.IOException{
        if(!preferencesWritable)throw new java.io.IOException(tr("Preferências inválidas; restaure um backup primeiro."));
        appStore.save(options);preferences=options;applyTheme();
        if(!locked()){focusDuration.getValueFactory().setValue(options.focus());breakDuration.getValueFactory().setValue(options.rest());prepare(resting);} else { renderTimer(); }
    }
    private java.nio.file.Path chooseFile(boolean save,String title,String extension){
        javafx.stage.FileChooser chooser=new javafx.stage.FileChooser();chooser.setTitle(title);chooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter(extension.toUpperCase(Locale.ROOT),"*."+extension));
        if(save)chooser.setInitialFileName("FocusFlow-"+LocalDate.now()+"."+extension);
        java.io.File f=save?chooser.showSaveDialog(window):chooser.showOpenDialog(window);if(f==null)return null;
        var path=f.toPath().toAbsolutePath().normalize();if(save&&!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith("."+extension))path=path.resolveSibling(path.getFileName()+"."+extension);return path;
    }
    private java.nio.file.Path documentsFolder() {
        // On Windows the shell resolves Documents, including redirected folders.
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            var folder = javax.swing.filechooser.FileSystemView.getFileSystemView().getDefaultDirectory();
            if (folder != null && folder.isDirectory()) return folder.toPath();
        }
        return java.nio.file.Path.of(System.getProperty("user.home"), "Documents");
    }
    private void resetAllData() {
        if (locked()) { settingsError(new IllegalStateException(tr("Encerre o intervalo antes de limpar os dados."))); return; }
        var destination = documentsFolder().resolve("FocusFlow");
        if (!confirm(tr("Limpar todos os dados"), tr("Os dados ativos serão limpos e os aparelhos autorizados receberão a nova cópia. Alterações offline ficam no diário e podem exigir confirmação no celular. Um dump recuperável será salvo em ")+destination+tr(". O FocusFlow continuará aberto."), tr("Criar dump e limpar"))) return;
        if (locked()||!canReloadSync()) return;
        try {
            var dump = DataBackup.dumpAndReset(AppSettings.directory(), destination);
            reloadMaintenance();
            showThemedDialog(new Alert(Alert.AlertType.INFORMATION,tr("Dados limpos. A sincronização enviará a nova cópia aos aparelhos autorizados. Backup: ")+dump));
        } catch(Exception ex) { if(!exiting)settingsError(ex); }
    }
    private void reloadMaintenance() throws java.io.IOException {
        ticker.stop();ringPulse.stop();waitingRemoteFinish=false;focusJournaled=false;
        // No live session is permitted during maintenance. Reload even if durations did not change.
        try {notifications=notificationStore.load();notificationWritable=true;prepare(false);reloadSyncModels();nextSyncRetry=0;syncApplyStatus=tr("Nova cópia disponível para os aparelhos autorizados.");}
        catch(java.io.IOException|RuntimeException ex){
            // Do not allow old in-memory state to overwrite committed replacement.
            goalsWritable=false;tasksWritable=false;sessionsWritable=false;preferencesWritable=false;notificationWritable=false;syncCenter.close();exiting=true;
            Platform.exit();throw new java.io.IOException(tr("Dados preservados. Reabra o aplicativo para recarregar."),ex);
        }
    }
    private void setSlimePetEnabled(boolean enabled) throws java.util.prefs.BackingStoreException {
        localPrefs.putBoolean("slime.pixel.enabled", enabled);
        try { localPrefs.flush(); }
        catch (java.util.prefs.BackingStoreException ex) {
            localPrefs.putBoolean("slime.pixel.enabled", slimePetEnabled);
            throw ex;
        }
        slimePetEnabled = enabled;
        slimePet.setEnabled(enabled);
    }

    private void pairingSettings(){
        VBox card=settingsCard(tr("Sincronização"),tr("Mantenha seus dispositivos atualizados."),"floating","#38bdf8");
        VBox body=new VBox(10); card.getChildren().add(body);content.getChildren().add(card);
        directSettingsBody=body;refreshSyncCenter(body,0);
    }
    private void startNearby()throws Exception{if(nearbyResponder!=null)return;String name=System.getenv("COMPUTERNAME");nearbyResponder=new NearbyDevices.Responder(LocalData.deviceId(),name==null?"FocusFlow PC":name,NearbyDevices.PC);syncCenter.directEnabled(true);}
    private void stopNearby(){syncCenter.directEnabled(false);if(nearbyResponder!=null){nearbyResponder.close();nearbyResponder=null;}}
    private boolean addingSyncDevice,showSyncConflicts;
    private long nextNetworkCheck;
    private final Map<UUID,Label> connectionLabels=new HashMap<>();
    private Label syncStateLabel;
    private void maintainSyncConnection(){
        if(exiting||!localPrefs.getBoolean("sync.network.enabled",false))return;
        long now=System.nanoTime();if(now<nextNetworkCheck)return;nextNetworkCheck=now+10_000_000_000L;
        if(Platform.isNestedLoopRunning())return;
        try{
            if(syncCenter.running()&&!DesktopPairing.addresses().contains(syncCenter.endpoint().getAddress())){stopNearby();syncCenter.close();}
            if(!syncCenter.running())restoreSyncNetwork();
            if(syncCenter.running()&&nearbyResponder==null)startNearby();
        }catch(Exception ex){syncApplyStatus=tr("Rede indisponível: ")+ex.getMessage();}
    }
    private String peerConnection(UUID peer){
        if(!localPrefs.getBoolean("sync.network.enabled",false))return tr("Sincronização pausada");
        Instant seen=syncCenter.lastSeen(peer);
        if(!syncCenter.running()||seen==null||!seen.isAfter(Instant.now().minusSeconds(15)))return tr("Aguardando conexão");
        return switch(syncTransport.verification(peer)){case 1->tr("Sincronizado");case 2->tr("Dados divergentes");default->tr("Conectado • atualizando");};
    }
    private void refreshConnectionLabels(){
        if(directSettingsBody==null||directSettingsBody.getScene()==null)return;
        if(syncStateLabel!=null)syncStateLabel.setText(!localPrefs.getBoolean("sync.network.enabled",false)?tr("Desativada"):syncCenter.running()?tr("Ativa"):tr("Aguardando rede"));
        connectionLabels.forEach((id,l)->l.setText(peerConnection(id)));
    }
    private void toggleSync(boolean enabled)throws Exception{
        if(!enabled){localPrefs.putBoolean("sync.network.enabled",false);stopNearby();syncCenter.close();addingSyncDevice=false;return;}
        localPrefs.putBoolean("sync.network.enabled",true);autoApplyPlanning=true;localPrefs.putBoolean("sync.auto.planning",true);nextNetworkCheck=0;maintainSyncConnection();
        if(!syncCenter.running()){var hosts=DesktopPairing.addresses();if(hosts.size()>1){var host=chooseSyncAddress();if(host!=null){enableSyncNetwork(host);startNearby();}}}
    }
    private void nearbyControls(VBox body){
        VBox results=new VBox(8);Button scan=new Button(tr("Buscar novamente")),qr=new Button("QR Code");
        settingsButton(scan,"floating","#38bdf8",false);settingsButton(qr,"floating","#38bdf8",false);
        qr.setOnAction(e->{openPairing();addingSyncDevice=false;refreshSyncCenter(body,0);});
        scan.setOnAction(e->{scan.setDisable(true);results.getChildren().setAll(label(tr("Procurando aparelhos…"),"muted"));Thread worker=new Thread(()->{try{var peers=NearbyDevices.scan(NearbyDevices.MOBILE);Platform.runLater(()->{if(results.getScene()==null)return;scan.setDisable(false);results.getChildren().clear();for(var peer:peers){if(knownPeer(peer.id))continue;nearbyNames.put(peer.id,peer.name);localPrefs.put("sync.peer.name."+peer.id,peer.name);VBox details=new VBox(3,label(peer.name,"section-title"),label(tr("Disponível"),"muted"));HBox.setHgrow(details,Priority.ALWAYS);Button connect=new Button(tr("Conectar"));connect.getStyleClass().add("primary");connect.setOnAction(ev->requestDirectPairing(peer,body));HBox row=new HBox(10,settingsGlyph("floating","#38bdf8"),details,connect);row.setAlignment(Pos.CENTER_LEFT);results.getChildren().add(row);}if(results.getChildren().isEmpty())results.getChildren().add(label(tr("Nenhum novo aparelho encontrado."),"muted"));});}catch(Exception ex){Platform.runLater(()->{scan.setDisable(false);results.getChildren().setAll(label(tr("Busca indisponível."),"muted"));});}},"FocusFlow-nearby-scan");worker.setDaemon(true);worker.start();});
        body.getChildren().addAll(label(tr("Adicionar dispositivo"),"section-title"),results,new FlowPane(8,8,scan,qr));Platform.runLater(()->{if(scan.getScene()!=null)scan.fire();});
    }
    private boolean directDialogOpen;private VBox directSettingsBody;private java.util.Set<UUID> lastDirectDevices=java.util.Set.of();
    private void requestDirectPairing(NearbyDevices.Peer peer,VBox body){
        try{if(!syncCenter.running()){toggleSync(true);if(!syncCenter.running())throw new java.io.IOException(tr("Rede indisponível"));}if(nearbyResponder==null)startNearby();
            var source=syncCenter.endpoint().getAddress();UUID owner=LocalData.deviceId();Thread t=new Thread(()->{try{NearbyDevices.request(peer,owner,source);Platform.runLater(()->{syncApplyStatus=tr("Pedido enviado para ")+peer.name+tr(". Abra o FocusFlow no celular e aceite.");addingSyncDevice=false;if(body.getScene()!=null){refreshSyncCenter(body,0);body.getChildren().add(1,label(tr("Pedido enviado. Aceite no outro aparelho."),"muted"));}});}catch(Exception e){Platform.runLater(()->settingsError(e));}},"FocusFlow-direct-request");t.setDaemon(true);t.start();
        }catch(Exception ex){settingsError(ex);}
    }
    private void pollDirectPairing(){
        if(exiting||directDialogOpen||!localPrefs.getBoolean("sync.network.enabled",false)||nearbyResponder==null||!syncCenter.running()||window==null||!window.isShowing()||Platform.isNestedLoopRunning()||javafx.stage.Window.getWindows().stream().anyMatch(w->w!=window&&w.isShowing()))return;
        try{var devices=syncCenter.devices();if(!devices.equals(lastDirectDevices)){lastDirectDevices=java.util.Set.copyOf(devices);if(directSettingsBody!=null&&directSettingsBody.getScene()!=null)refreshSyncCenter(directSettingsBody,0);}}catch(Exception ignored){}
        var prompt=syncCenter.directPrompt();if(prompt==null)return;directDialogOpen=true;
        Platform.runLater(()->{try{if(!window.isShowing()){syncCenter.rejectDirect(prompt);return;}String name=nearbyNames.getOrDefault(prompt.peer(),tr("Celular próximo"));ButtonType accept=new ButtonType(tr("Aceitar"),ButtonBar.ButtonData.OK_DONE),reject=new ButtonType(tr("Recusar"),ButtonBar.ButtonData.CANCEL_CLOSE);Alert dialog=new Alert(Alert.AlertType.CONFIRMATION,tr("Confira se o mesmo código aparece no celular. Só aceite se os dois códigos forem iguais. Seus dados serão compartilhados com esse celular.\n\n")+prompt.code(),accept,reject);dialog.setTitle(tr("Pedido de conexão"));dialog.setHeaderText(name+tr(" deseja conectar"));if(showThemedDialog(dialog).orElse(reject)==accept){if(syncCenter.approveDirect(prompt)){autoApplyPlanning=true;localPrefs.putBoolean("sync.auto.planning",true);syncApplyStatus=tr("Pedido autorizado. Aguardando o celular.");}else syncApplyStatus=tr("Pedido expirado. Tente novamente.");}else syncCenter.rejectDirect(prompt);}finally{directDialogOpen=false;}});
    }
    private boolean knownPeer(UUID peer){try{return syncCenter.devices().contains(peer);}catch(Exception ex){return false;}}
    private void refreshSyncCenter(VBox body,int page){
        body.getChildren().clear();connectionLabels.clear();
        boolean online=syncCenter.running(),enabled=localPrefs.getBoolean("sync.network.enabled",false);
        syncStateLabel=label(enabled?(online?tr("Ativa"):tr("Aguardando rede")):tr("Desativada"),"muted");
        CheckBox toggle=new CheckBox(tr("Sincronização automática"));toggle.setSelected(enabled);
        toggle.setOnAction(e->{try{toggleSync(toggle.isSelected());}catch(Exception ex){settingsError(ex);}refreshSyncCenter(body,0);});
        HBox top=new HBox(12,toggle,syncStateLabel);top.setAlignment(Pos.CENTER_LEFT);body.getChildren().add(top);
        try{
            var ids=new ArrayList<>(syncCenter.devices());ids.sort(Comparator.naturalOrder());
            for(var peer:ids){
                String name=nearbyNames.getOrDefault(peer,localPrefs.get("sync.peer.name."+peer,tr("Celular ")+peer.toString().substring(0,8)));
                Label status=label(peerConnection(peer),"muted");connectionLabels.put(peer,status);
                VBox text=new VBox(3,label(name,"section-title"),status);HBox.setHgrow(text,Priority.ALWAYS);
                Button menu=new Button("⋯");menu.getStyleClass().add("secondary");menu.setAccessibleText(tr("Gerenciar ")+name);
                ContextMenu actions=new ContextMenu();MenuItem revoke=new MenuItem(tr("Remover dispositivo"));actions.getItems().add(revoke);menu.setOnAction(e->actions.show(menu,javafx.geometry.Side.BOTTOM,0,0));
                revoke.setOnAction(e->{if(!confirm(tr("Remover dispositivo"),tr("O acesso será revogado. Seus dados serão preservados."),tr("Remover")))return;try{syncCenter.revoke(peer);nextNetworkCheck=0;maintainSyncConnection();}catch(Exception ex){settingsError(ex);}refreshSyncCenter(body,0);});
                HBox row=new HBox(10,settingsGlyph("floating","#38bdf8"),text,menu);row.setAlignment(Pos.CENTER_LEFT);VBox item=panel();item.getChildren().add(row);body.getChildren().add(item);
            }
            if(ids.isEmpty()&&enabled)body.getChildren().add(label(tr("Nenhum dispositivo vinculado."),"muted"));
            if(enabled){Button add=new Button(addingSyncDevice?tr("Fechar busca"):tr("Adicionar dispositivo"));settingsButton(add,"floating","#38bdf8",true);add.setOnAction(e->{addingSyncDevice=!addingSyncDevice;refreshSyncCenter(body,0);});body.getChildren().add(add);if(addingSyncDevice)nearbyControls(body);}
            if(LocalData.resetRequests()>0){Button approveReset=new Button(tr("Revisar solicitação de limpeza"));settingsButton(approveReset,"trash","#ef4444",true);approveReset.setOnAction(e->resetAllData());body.getChildren().add(approveReset);}
            var pending=LocalData.pendingSync();var conflicts=LocalData.syncConflicts();
            long ready=pending.stream().filter(p->p.assessment().state()==io.github.dcckaue.focusflow.core.SyncPlanner.State.READY&&SyncMaterializer.supported(p.assessment().incoming())).count();
            long protectedCount=pending.stream().filter(p->!SyncMaterializer.supported(p.assessment().incoming())||io.github.dcckaue.focusflow.core.SyncPlanner.maintenance(p.assessment().incoming())).count();
            long temporal=pending.stream().filter(p->SyncApply.temporalEntity(p.assessment().incoming())).count();
            VBox technical=new VBox(7);var totals=LocalData.syncJournalCounts();technical.getChildren().addAll(label("ID: "+LocalData.deviceId(),"muted"),label(online?tr("Endereço: ")+syncCenter.endpoint():tr("Rede desativada"),"muted"),label(LocalData.resetStatus(),"muted"),label(tr("Diário: ")+totals[0]+tr(" tarefas • ")+totals[1]+tr(" objetivos • ")+totals[2]+tr(" histórico • ")+totals[3]+tr(" cronômetro"),"muted"),label(pending.size()+tr(" na caixa de entrada • ")+ready+tr(" prontos • ")+protectedCount+tr(" protegidos • ")+temporal+tr(" tempo/histórico"),"muted"));
            if(!syncApplyStatus.isEmpty())technical.getChildren().add(label(syncApplyStatus,"muted"));
            if(enabled&&!online){Button selectNetwork=new Button(tr("Selecionar rede"));selectNetwork.setOnAction(e->{try{var host=chooseSyncAddress();if(host!=null&&!syncCenter.running()){enableSyncNetwork(host);startNearby();}}catch(Exception ex){settingsError(ex);}refreshSyncCenter(body,0);});technical.getChildren().add(selectNetwork);}
            if(enabled&&!autoApplyPlanning){Button retry=new Button(tr("Retomar aplicação automática"));retry.setOnAction(e->{autoApplyPlanning=true;localPrefs.putBoolean("sync.auto.planning",true);nextSyncRetry=0;refreshSyncCenter(body,0);});technical.getChildren().add(retry);}
            for(var node:technical.getChildren())if(node instanceof Label l)l.setWrapText(true);
            TitledPane diagnostics=new TitledPane(tr("Detalhes técnicos"),technical);diagnostics.setExpanded(syncDetailsExpanded);diagnostics.expandedProperty().addListener((o,old,value)->syncDetailsExpanded=value);body.getChildren().add(diagnostics);

            Button apply=new Button(tr("Aplicar alterações compatíveis"));settingsButton(apply,"info","#38bdf8",true);apply.setDisable(pending.stream().noneMatch(p->(!locked()||SyncApply.planning(p.assessment().incoming())||SyncApply.temporalEntity(p.assessment().incoming()))&&SyncMaterializer.supported(p.assessment().incoming())&&(p.assessment().state()==io.github.dcckaue.focusflow.core.SyncPlanner.State.READY||io.github.dcckaue.focusflow.core.SyncPlanner.resolution(p.assessment().incoming()))));apply.setOnAction(e->{applySyncChanges(null,null,null);if(!exiting)refreshSyncCenter(body,page);});
            if(!apply.isDisabled())technical.getChildren().add(apply);
            if(conflicts.isEmpty()){showSyncConflicts=false;return;}
            Button review=new Button(showSyncConflicts?tr("Ocultar conflitos"):conflicts.size()+tr(" conflitos para revisar"));review.getStyleClass().add("secondary");review.setOnAction(e->{showSyncConflicts=!showSyncConflicts;refreshSyncCenter(body,0);});body.getChildren().add(review);if(!showSyncConflicts)return;
            int last=Math.max(0,(conflicts.size()-1)/10),current=Math.min(Math.max(0,page),last);
            for(var p:conflicts.subList(current*10,Math.min(conflicts.size(),current*10+10))){
                var a=p.assessment();var remote=a.incoming();var head=a.localHead();
                VBox item=panel();item.setSpacing(8);item.getChildren().addAll(label(syncEntity(remote.entityType())+" • "+remote.entityId(),"section-title"));
                var two=new HBox(8,syncVersion(tr("Versão atual"),head),syncVersion(tr("Versão recebida"),remote));
                for(var node:two.getChildren())HBox.setHgrow(node,Priority.ALWAYS);item.getChildren().add(two);
                var decision=p.decision();var choiceText=label(decision==null?tr("Aguardando escolha"):decision.choice()==SyncInbox.Choice.KEEP_LOCAL?tr("Escolha registrada: versão atual"):tr("Escolha registrada: versão recebida"),"muted");item.getChildren().add(choiceText);
                if(head==null){var wait=label(tr("Conflito entre ramos remotos. Aguarda suporte de resolução."),"muted");wait.setWrapText(true);item.getChildren().add(wait);}
                else {
                    Button localButton=new Button(tr("Manter atual")),remoteButton=new Button(tr("Manter recebida"));
                    localButton.getStyleClass().add(decision!=null&&decision.choice()==SyncInbox.Choice.KEEP_LOCAL?"primary":"secondary");remoteButton.getStyleClass().add(decision!=null&&decision.choice()==SyncInbox.Choice.KEEP_REMOTE?"primary":"secondary");
                    localButton.setOnAction(e->chooseConflict(body,current,remote.eventId(),head.eventId(),SyncInbox.Choice.KEEP_LOCAL));
                    remoteButton.setOnAction(e->chooseConflict(body,current,remote.eventId(),head.eventId(),SyncInbox.Choice.KEEP_REMOTE));
                    FlowPane choices=new FlowPane(8,8,localButton,remoteButton);
                    if(!SyncTemporal.history(remote)&&SyncMaterializer.supported(remote)&&decision!=null){Button resolve=new Button(tr("Aplicar escolha"));resolve.getStyleClass().add("primary");resolve.setOnAction(e->{applySyncChanges(remote.eventId(),head.eventId(),decision.choice());if(!exiting)refreshSyncCenter(body,current);});choices.getChildren().add(resolve);}
                    item.getChildren().add(choices);
                }
                body.getChildren().add(item);
            }
            Button prev=new Button(tr("Anterior")),next=new Button(tr("Próxima"));prev.setDisable(current==0);next.setDisable(current==last);prev.setOnAction(e->refreshSyncCenter(body,current-1));next.setOnAction(e->refreshSyncCenter(body,current+1));
            HBox pagination=new HBox(10,prev,label(tr("Página ")+(current+1)+tr(" de ")+(last+1),"muted"),next);pagination.setAlignment(Pos.CENTER);body.getChildren().add(pagination);
        }catch(Exception ex){var error=label(tr("Não foi possível consultar a central: ")+ex.getMessage(),"muted");error.setWrapText(true);body.getChildren().add(error);}
    }
    private String syncTime(Instant t){return DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault()).format(t);}
    private String syncEntity(String type){return switch(type){case "TASK"->tr("Tarefa");case "GOAL"->tr("Objetivo");case "FOCUS"->tr("Cronômetro");case "SESSION"->tr("Histórico");case "TEMPLATES"->tr("Modelos pessoais");case "SETTING"->tr("Duração padrão");default->type;};}
    private VBox syncVersion(String title,io.github.dcckaue.focusflow.core.SyncEvent event){
        VBox box=new VBox(5);box.setMinWidth(0);box.setPrefWidth(250);box.setMaxWidth(Double.MAX_VALUE);
        var head=label(title,"section-title");box.getChildren().add(head);
        if(event==null){box.getChildren().add(label(tr("Sem versão local"),"muted"));return box;}
        var meta=label(tr("Origem: ")+event.deviceId()+"\n"+syncTime(event.occurredAt())+" • v"+event.version()+" • "+event.action(),"muted");meta.setWrapText(true);
        String payload=event.afterJson();String display;
        try{var fields=SyncMaterializer.decode(payload);if(fields==null)display=tr("Registro excluído / sessão encerrada");else{var out=new StringBuilder();fields.forEach((k,v)->out.append(k).append(": ").append(v).append('\n'));display=out.toString();}}catch(Exception ex){display=tr("Conteúdo não reconhecido. Mantido pendente.");}
        TextArea details=new TextArea(display);details.setEditable(false);details.setWrapText(true);details.setPrefRowCount(4);details.setMinWidth(0);
        box.getChildren().addAll(meta,details);return box;
    }
    private void chooseConflict(VBox body,int page,UUID event,UUID head,SyncInbox.Choice choice){try{LocalData.decideSync(event,head,choice);applySyncChanges(event,head,choice);}catch(Exception ex){settingsError(ex);}if(!exiting)refreshSyncCenter(body,page);}
    // Run on FX thread only; no editor or timer may observe a partially refreshed model.
    private boolean canReloadSync(){return !exiting&&!closePromptOpen&&!debugInterval&&!debugOpen&&goalsWritable&&tasksWritable&&sessionsWritable&&preferencesWritable&&!Platform.isNestedLoopRunning()&&javafx.stage.Window.getWindows().stream().noneMatch(w->w!=window&&w.isShowing());}
    private void reloadSyncModels() throws java.io.IOException {
        try {
            var nextGoals=goalStore.load();var nextTasks=taskStore.load();var nextSessions=sessionStore.load();var nextPreferences=appStore.load();
            goals.clear();goals.addAll(nextGoals);tasks.clear();tasks.addAll(nextTasks);sessions.clear();sessions.addAll(nextSessions);
            if(!preferences.equals(nextPreferences)){preferences=nextPreferences;if(!locked()){focusDuration.getValueFactory().setValue(preferences.focus());breakDuration.getValueFactory().setValue(preferences.rest());prepare(resting);}applyTheme();}
            double scroll=workspaceScroll==null?0:workspaceScroll.getVvalue();showPage(currentPage);if(workspaceScroll!=null)workspaceScroll.setVvalue(scroll);
        } catch(java.io.IOException|RuntimeException ex){
            // Transaction has committed; never let stale in-memory lists overwrite it.
            goalsWritable=false;tasksWritable=false;sessionsWritable=false;preferencesWritable=false;syncCenter.close();exiting=true;
            try{settingsError(new java.io.IOException(tr("Dados sincronizados foram preservados. Reabra o FocusFlow para recarregar."),ex));}finally{Platform.exit();}
            throw new java.io.IOException(tr("Recarregamento não concluído"),ex);
        }
    }
    private void reloadLive(io.github.dcckaue.focusflow.core.FocusSnapshot before)throws java.io.IOException{
        var after=LocalData.activeFocus();
        if(!Objects.equals(before,after)){
            ticker.stop();ringPulse.stop();waitingRemoteFinish=false;focusJournaled=false;
            if(after==null){prepare(before!=null&&before.phase()==io.github.dcckaue.focusflow.core.FocusSnapshot.Phase.FOCUS);}
            else restoreActiveFocus(after,0);
        }
        reloadSyncModels();
    }
    private void autoApplySync(){
        if(!autoApplyPlanning||!syncCenter.running()||!canReloadSync())return;
        long now=System.nanoTime();boolean incoming=syncTransport.consumeIncoming();if(!incoming&&now<nextSyncRetry)return;nextSyncRetry=now+4_000_000_000L;
        try{var before=LocalData.activeFocus();int count=LocalData.applyLive();if(count>=99)nextSyncRetry=0;if(count>0){syncApplyStatus=count+tr(" alterações compatíveis aplicadas automaticamente.");reloadLive(before);}else if(incoming&&directSettingsBody!=null&&directSettingsBody.getScene()!=null&&!addingSyncDevice)refreshSyncCenter(directSettingsBody,0);}
        catch(Exception ex){autoApplyPlanning=false;localPrefs.putBoolean("sync.auto.planning",false);syncApplyStatus=tr("Aplicação automática suspensa: ")+ex.getMessage();if(!exiting)notifyUser(tr("Sincronização pendente"),tr("Consulte os detalhes técnicos da sincronização."),false);}
    }
    private void applySyncChanges(UUID event,UUID head,SyncInbox.Choice choice){
        try{
            if(!canReloadSync())throw new java.io.IOException(tr("Feche os diálogos antes de aplicar alterações."));
            if(!confirm(tr("Aplicar sincronização"),tr("Os dados serão recarregados sem encerrar o FocusFlow. Continuar?"),tr("Aplicar")))return;
            if(!canReloadSync())throw new java.io.IOException(tr("Feche os diálogos antes de aplicar alterações."));
            var before=LocalData.activeFocus();
            int count;if(event==null)count=before==null?LocalData.applyReady(true):LocalData.applyLive();else{if(before!=null && LocalData.syncConflicts().stream().anyMatch(x->x.assessment().incoming().eventId().equals(event)&&!SyncApply.planning(x.assessment().incoming())&&!SyncTemporal.focus(x.assessment().incoming())))throw new java.io.IOException(tr("Encerre o intervalo antes de alterar configurações."));LocalData.resolveSync(event,head,choice);count=1;}
            if(count==0){showThemedDialog(new Alert(Alert.AlertType.INFORMATION,tr("Nenhuma alteração compatível pronta para aplicação.")));return;}
            syncApplyStatus=count+tr(" alterações aplicadas.");reloadLive(before);
        }catch(Exception ex){if(!exiting)settingsError(ex);}
    }
    private void enableSyncNetwork(java.net.Inet4Address host)throws Exception{
        syncCenter.start(host);autoApplyPlanning=true;localPrefs.putBoolean("sync.auto.planning",true);syncCenter.directEnabled(nearbyResponder!=null);localPrefs.put("sync.network.host",host.getHostAddress());localPrefs.putBoolean("sync.network.enabled",true);
        syncApplyStatus=tr("Rede de sincronização ativa.");
    }
    private void restoreSyncNetwork(){
        if(exiting||syncCenter.running()||!localPrefs.getBoolean("sync.network.enabled",false))return;
        try{var hosts=DesktopPairing.addresses();String previous=localPrefs.get("sync.network.host","");
            var host=hosts.stream().filter(h->h.getHostAddress().equals(previous)).findFirst().orElse(null);
            if(host==null&&hosts.size()==1)host=hosts.get(0);
            if(host==null)throw new java.io.IOException(tr("Endereço da rede mudou; selecione novamente a rede privada nas configurações."));
            enableSyncNetwork(host);
        }catch(Exception ex){syncApplyStatus=tr("Rede não iniciada: ")+ex.getMessage();}
    }
    private java.net.Inet4Address chooseSyncAddress()throws Exception{
        var addresses=DesktopPairing.addresses();if(addresses.isEmpty())throw new java.io.IOException(tr("Conecte o computador à rede local IPv4."));
        if(addresses.size()==1)return addresses.get(0);
        var choice=new ChoiceDialog<java.net.Inet4Address>(addresses.get(0),addresses);choice.setTitle(tr("Rede local"));choice.setHeaderText(tr("Selecione o endereço da rede do celular"));return showThemedDialog(choice).orElse(null);
    }
    private void openPairing(){openPairing(null);}
    private void openPairing(String target){
        try{
            if(!syncCenter.running()){
                var address=chooseSyncAddress();if(address==null)return;
                enableSyncNetwork(address);
            }
            if(nearbyResponder==null){try{startNearby();localPrefs.putBoolean("sync.nearby.visible",true);}catch(Exception ignored){}}
            var ticket=syncCenter.issuePairing();
            try{
                String code=syncCenter.enableNearbyPairing(ticket);
                Dialog<ButtonType> dialog=new Dialog<>();dialog.setTitle(target==null?tr("Conectar dispositivo"):tr("Conectar • ")+target);dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
                var qr=new javafx.scene.image.ImageView(PairingQr.image(ticket));qr.setSmooth(false);
                Label status=label(tr("Válido por 02:00"),"muted");Label digits=label(code,"section-title");digits.setStyle("-fx-font-size: 19px; -fx-font-family: monospace;");
                Label instruction=label(tr("No celular, escolha este PC na busca e digite o código ou escaneie o QR."),"muted");instruction.setWrapText(true);instruction.setMaxWidth(350);
                Button copyCode=new Button(tr("Copiar convite completo"));copyCode.setOnAction(e->{if(!syncCenter.pairingPending())return;var clip=new javafx.scene.input.ClipboardContent();clip.putString(ticket.toUri());javafx.scene.input.Clipboard.getSystemClipboard().setContent(clip);});
                VBox body=new VBox(12,instruction,digits,qr,status,copyCode);body.setAlignment(Pos.CENTER);dialog.getDialogPane().setContent(body);
                long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(Math.max(0,ticket.expiresAtMillis()-System.currentTimeMillis()));
                Timeline timer=new Timeline(new KeyFrame(Duration.millis(250),e->{long left=Math.max(0,(deadline-System.nanoTime()+999_999_999)/1_000_000_000);if(!syncCenter.pairingPending()||left==0){qr.setImage(null);qr.setVisible(false);qr.setManaged(false);digits.setText("");copyCode.setDisable(true);status.setText(syncCenter.pairingEnrolled()?tr("Dispositivo conectado!"):tr("Convite expirado ou encerrado."));}else status.setText(String.format(tr("Válido por %02d:%02d"),left/60,left%60));}));
                timer.setCycleCount(Animation.INDEFINITE);timer.play();try{showThemedDialog(dialog);}finally{timer.stop();qr.setImage(null);}
            }finally{syncCenter.cancelPairing();}
        }catch(Exception ex){settingsError(ex);}
    }

    private void generalSettings(){
        VBox p=settingsCard(tr("Aparência e duração padrão"),tr("Personalize o tema e os intervalos de foco."),"appearance","#38bdf8");
        CheckBox light=new CheckBox(tr("Tema claro"));light.setSelected(preferences.light());
        var accentChoice = new javafx.beans.property.SimpleObjectProperty<AppSettings.Accent>(preferences.accent());
        javafx.scene.Node accent = accentPicker(accentChoice);
        Spinner<Integer> focus=new Spinner<>(1,180,preferences.focus()),rest=new Spinner<>(1,60,preferences.rest());
        boolean[] syncing={false};
        Runnable autoSave=()->{
            if(syncing[0] || !preferencesWritable)return;
            var options=new AppSettings.Options(light.isSelected(),accentChoice.get(),focus.getValue(),rest.getValue());
            if(options.equals(preferences))return;
            try {
                saveGeneral(options);
            } catch(Exception ex) {
                syncing[0]=true;
                try { light.setSelected(preferences.light()); accentChoice.set(preferences.accent()); focus.getValueFactory().setValue(preferences.focus()); rest.getValueFactory().setValue(preferences.rest()); }
                finally { syncing[0]=false; }
                settingsError(ex);
            }
        };
        light.selectedProperty().addListener((o,a,b)->autoSave.run());
        accentChoice.addListener((o,a,b)->autoSave.run());
        focus.valueProperty().addListener((o,a,b)->autoSave.run());
        rest.valueProperty().addListener((o,a,b)->autoSave.run());
        light.setDisable(!preferencesWritable); accent.setDisable(!preferencesWritable);
        focus.setDisable(!preferencesWritable); rest.setDisable(!preferencesWritable);
        p.getChildren().addAll(light,settingsField(tr("Cor do tema"),accent,"appearance"),settingsField(tr("Foco padrão (min)"),focus,"clock"),settingsField(tr("Descanso padrão (min)"),rest,"clock"));
        if(!preferencesWritable)p.getChildren().add(label(tr("Preferências inválidas. Arquivo preservado."),"muted"));content.getChildren().add(p);

        elementalSettings(accent);
        VBox pet=settingsCard(tr("Mascote slime"),tr("Um pet fofo e engraçado para fazer companhia."),"fun","#a78bfa");
        CheckBox slimeToggle=new CheckBox(tr("Ativar pet slime roxo")); slimeToggle.setSelected(slimePetEnabled);
        slimeToggle.setOnAction(e -> {
            try { setSlimePetEnabled(slimeToggle.isSelected()); }
            catch(Exception ex) { slimeToggle.setSelected(slimePetEnabled); settingsError(ex); }
        });
        pet.getChildren().add(slimeToggle); content.getChildren().add(pet);
        pairingSettings();
        VBox data=settingsCard(tr("Dados e backup"),tr("Proteja, exporte e recupere seus dados locais."),"backup","#22c55e");
        Button backup=new Button(tr("Criar backup ZIP")),restore=new Button(tr("Restaurar backup")),csv=new Button(tr("Exportar histórico CSV")),folder=new Button(tr("Abrir pasta de dados"));
        backup.setOnAction(e->{try{var file=chooseFile(true,tr("Salvar backup"),"zip");if(file!=null){DataBackup.exportZip(AppSettings.directory(),file);notifyUser("Backup",tr("Backup salvo."),false);}}catch(Exception ex){settingsError(ex);}});
        restore.setOnAction(e->{if(locked()){settingsError(new IllegalStateException(tr("Encerre o intervalo antes de restaurar.")));return;}try{var file=chooseFile(false,tr("Selecionar backup FocusFlow"),"zip");if(file==null)return;if(showThemedDialog(new Alert(Alert.AlertType.CONFIRMATION,tr("A restauração substitui os dados ativos e disponibiliza uma nova cópia aos dispositivos. O FocusFlow continuará aberto. Continuar?"),ButtonType.YES,ButtonType.NO)).orElse(ButtonType.NO)!=ButtonType.YES)return;if(locked()||!canReloadSync())return;var dir=AppSettings.directory();java.nio.file.Files.createDirectories(dir);DataBackup.exportZip(dir,dir.resolve("antes-restaurar-"+UUID.randomUUID()+".zip"));DataBackup.restore(dir,file);reloadMaintenance();showThemedDialog(new Alert(Alert.AlertType.INFORMATION,tr("Backup restaurado. A nova cópia será sincronizada com seus aparelhos.")));}catch(Exception ex){settingsError(ex);}});
        csv.setDisable(!sessionsWritable);csv.setOnAction(e->{try{var file=chooseFile(true,tr("Exportar histórico"),"csv");if(file!=null){DataBackup.csv(file,sessions);notifyUser(tr("Histórico"),tr("CSV exportado."),false);}}catch(Exception ex){settingsError(ex);}});
        folder.setOnAction(e->{try{var dir=AppSettings.directory();java.nio.file.Files.createDirectories(dir);java.awt.Desktop.getDesktop().open(dir.toFile());}catch(Exception ex){settingsError(ex);}});
        settingsButton(backup,"download","#4ade80",false); settingsButton(restore,"upload","#60a5fa",false); settingsButton(csv,"file","#a78bfa",false); settingsButton(folder,"folder","#eab308",false);
        FlowPane actions=new FlowPane(10,10,backup,restore,csv,folder);data.getChildren().addAll(actions,label(tr("Backup inclui objetivos, tarefas, histórico e preferências. Guarde uma cópia fora do computador."),"muted"));content.getChildren().add(data);
        VBox danger=settingsCard(tr("Limpeza geral"),tr("Recomece sua experiência no FocusFlow."),"reset","#ef4444");
        Button wipe=new Button(tr("Limpar dados, criar dump e sincronizar limpeza")); settingsButton(wipe,"trash","#ef4444",false); wipe.getStyleClass().add("settings-danger");
        wipe.setOnAction(e->resetAllData());
        Button dumps=new Button(tr("Abrir pasta de dumps")); dumps.setOnAction(e->{try{var dir=documentsFolder().resolve("FocusFlow");java.nio.file.Files.createDirectories(dir);java.awt.Desktop.getDesktop().open(dir.toFile());}catch(Exception ex){settingsError(ex);}});
        settingsButton(dumps,"folder","#94a3b8",false);
        wipe.setMaxWidth(Double.MAX_VALUE); dumps.setMaxWidth(Double.MAX_VALUE);
        var explanation=label(tr("Ao limpar os dados, um arquivo de recuperação será criado automaticamente. Backups existentes serão preservados."),"muted"); explanation.setWrapText(true);
        var location=new HBox(8,settingsGlyph("folder","#eab308"),label(tr("Documentos/FocusFlow/"),"muted")); location.setAlignment(Pos.CENTER_LEFT);
        danger.getChildren().addAll(explanation,location,wipe,dumps);
        content.getChildren().add(danger);

    }
    @Override public void stop() { if(releaseTicker!=null)releaseTicker.stop();if(releaseStartup!=null)releaseStartup.stop();if(syncTicker!=null)syncTicker.stop(); stopNearby(); syncCenter.close(); LocalData.close(); brandClock.close(); snowEffect.close(); fireEffect.close(); cosmicEffect.close(); desktopToast.close(); confetti.stop(); slimePet.close(); ringPulse.stop(); timerMotion.stop(); pageTransitions.reset(content); if(navSlide!=null) navSlide.stop(); floatingClock.close(); if(ticker!=null) ticker.stop();if(reminderTicker!=null)reminderTicker.stop();removeTray(); }
}
