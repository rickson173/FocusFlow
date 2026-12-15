package io.github.dcckaue.focusflow;

import javafx.animation.FadeTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.stage.Popup;
import javafx.util.Duration;
import javafx.util.StringConverter;
import java.time.*;
import java.time.format.*;
import java.time.temporal.WeekFields;
import java.util.*;
import java.util.function.Supplier;

/** Shared visual controls. Display labels never replace the stored selection values. */
final class ModernInputs {
    private ModernInputs() {}

    static <T> ComboBox<T> combo() {
        ComboBox<T> box = new ComboBox<>();
        box.setCellFactory(list -> new ChoiceCell<>(box, false, false));
        box.setButtonCell(new ChoiceCell<>(box, false, true));
        box.setVisibleRowCount(8);
        animatePopup(box);
        return box;
    }
    static ComboBox<String> language() {
        ComboBox<String> box = combo();
        box.setCellFactory(list -> new ChoiceCell<>(box, true, false));
        box.setButtonCell(new ChoiceCell<>(box, true, true));
        return box;
    }
    private static void animatePopup(ComboBox<?> box) {
        box.addEventHandler(ComboBoxBase.ON_SHOWN, e -> {
            if (!MotionSettings.decorative(MotionSettings.Effect.CONTROLS)) return;
            if (box.getSkin() instanceof javafx.scene.control.skin.ComboBoxListViewSkin<?> skin) {
                Node popup = skin.getPopupContent();
                if (popup != null) {
                    FadeTransition fade = new FadeTransition(Duration.millis(90), popup);
                    fade.setFromValue(.65); fade.setToValue(1); fade.play();
                }
            }
        });
    }
    private static final class ChoiceCell<T> extends ListCell<T> {
        private final ComboBox<T> box;
        private final boolean language, closed;
        private final Label title = new Label(), mark = new Label("✓");
        private final HBox row = new HBox(9);
        ChoiceCell(ComboBox<T> box, boolean language, boolean closed) {
            this.box=box; this.language=language; this.closed=closed;
            title.getStyleClass().add("modern-choice-title");
            mark.getStyleClass().add("modern-choice-check");
            row.setAlignment(Pos.CENTER_LEFT); title.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(title, Priority.ALWAYS);
            mark.visibleProperty().bind(Bindings.createBooleanBinding(() -> !closed && getItem()!=null && Objects.equals(box.getValue(),getItem()), box.valueProperty(),itemProperty()));
            mark.managedProperty().bind(mark.visibleProperty());
        }
        @Override protected void updateItem(T value, boolean empty) {
            super.updateItem(value,empty);
            setText(null); setGraphic(null); setAccessibleText(null);
            if (empty || value==null) return;
            StringConverter<T> converter=box.getConverter();
            String display=converter==null?String.valueOf(value):converter.toString(value);
            title.setText(display); setAccessibleText(display);
            row.getChildren().clear();
            if (language) row.getChildren().add(flag("English (US)".equals(value)));
            row.getChildren().addAll(title,mark); setGraphic(row);
        }
    }
    // Vector flags: no emoji font or downloaded resources required on Windows.
    private static Node flag(boolean us) {
        Pane p=new Pane(); p.setMinSize(25,17);p.setPrefSize(25,17);p.setMaxSize(25,17);
        Rectangle clip=new Rectangle(25,17);clip.setArcWidth(4);clip.setArcHeight(4);p.setClip(clip);
        p.getChildren().add(new Rectangle(25,17,Color.web(us?"#ffffff":"#138344")));
        if(us){
            for(int i=0;i<13;i+=2){Rectangle stripe=new Rectangle(0,i*17.0/13,25,17.0/13);stripe.setFill(Color.web("#bd3444"));p.getChildren().add(stripe);}
            Rectangle canton=new Rectangle(0,0,11,9.2);canton.setFill(Color.web("#344a83"));p.getChildren().add(canton);
            for(int y=0;y<3;y++)for(int x=0;x<4;x++){Circle star=new Circle(1.5+x*2.6,1.5+y*2.8,.48,Color.WHITE);p.getChildren().add(star);}
        }else{
            Polygon diamond=new Polygon(12.5,2.0,23.0,8.5,12.5,15.0,2.0,8.5);diamond.setFill(Color.web("#f5d447"));
            Circle globe=new Circle(12.5,8.5,4.3,Color.web("#25458c"));
            Line band=new Line(8.8,7.3,16.2,9.5);band.setStroke(Color.WHITE);band.setStrokeWidth(.9);
            p.getChildren().addAll(diamond,globe,band);
        }
        p.setMouseTransparent(true);return p;
    }

    /** Localized date editor with direct month/year access, bounded choices and ISO migration. */
    static final class DateField extends HBox {
        private final ObjectProperty<LocalDate> value=new SimpleObjectProperty<>();
        private final TextField editor=new TextField();
        private final Button trigger=new Button();
        private final Popup popup=new Popup();
        private final Supplier<List<String>> styles;
        private final LocalDate min, max;
        private Locale locale;
        private boolean updating;
        DateField(LocalDate initial, Locale locale, LocalDate min, LocalDate max, boolean editable, Supplier<List<String>> styles) {
            this.locale=locale;this.min=min;this.max=max;this.styles=styles;
            getStyleClass().add("modern-date-field");setAlignment(Pos.CENTER_LEFT);setSpacing(0);setMaxWidth(Double.MAX_VALUE);
            editor.setEditable(editable);editor.setMaxWidth(Double.MAX_VALUE);HBox.setHgrow(editor,Priority.ALWAYS);
            SVGPath icon=new SVGPath();icon.setContent("M 3 5 H 17 V 17 H 3 Z M 3 8 H 17 M 6 3 V 7 M 14 3 V 7 M 7 11 H 9 M 12 11 H 14 M 7 14 H 9");icon.getStyleClass().add("modern-calendar-icon");
            trigger.setGraphic(icon);trigger.getStyleClass().add("modern-calendar-trigger");
            getChildren().addAll(editor,trigger);
            popup.setAutoHide(true);popup.setHideOnEscape(true);popup.setAutoFix(true);
            trigger.setOnAction(e -> {if(popup.isShowing())popup.hide();else showCalendar();});
            editor.setOnKeyPressed(e -> {if(e.getCode()==KeyCode.DOWN && e.isAltDown()){showCalendar();e.consume();}});
            editor.textProperty().addListener((o,a,b)->{if(!updating)value.set(parse(b));});
            editor.focusedProperty().addListener((o,a,b)->{if(!b && getValue()!=null)display(getValue());});
            editor.setOnAction(e->{if(getValue()!=null)display(getValue());e.consume();});
            sceneProperty().addListener((o,a,b)->{if(b==null)popup.hide();});
            setLocale(locale);setValue(initial);
        }
        ObjectProperty<LocalDate> valueProperty(){return value;}
        LocalDate getValue(){return value.get();}
        void setValue(LocalDate d){value.set(allowed(d)?d:null);display(value.get());}
        void setLocale(Locale next){
            LocalDate d=getValue();locale=next;
            editor.setPromptText(english()?"MM/DD/YYYY":"DD/MM/AAAA");
            trigger.setAccessibleText(english()?"Open calendar":"Abrir calendário");
            trigger.setTooltip(new Tooltip(trigger.getAccessibleText()));
            if(d!=null)display(d); if(popup.isShowing())popup.hide();
        }
        void setPromptText(String text){editor.setPromptText(text);}
        void focusEditor(){editor.requestFocus();}
        private boolean english(){return "en".equals(locale.getLanguage());}
        private boolean allowed(LocalDate d){return d!=null&&!d.isBefore(min)&&!d.isAfter(max);}
        private DateTimeFormatter format(){return DateTimeFormatter.ofPattern(english()?"MM/dd/uuuu":"dd/MM/uuuu",locale).withResolverStyle(ResolverStyle.STRICT);}
        private LocalDate parse(String s){
            if(s==null||s.isBlank())return null;
            for(DateTimeFormatter f:List.of(format(),DateTimeFormatter.ISO_LOCAL_DATE))try{LocalDate d=LocalDate.parse(s.strip(),f);return allowed(d)?d:null;}catch(DateTimeException ignored){}
            return null;
        }
        private void display(LocalDate d){updating=true;try{editor.setText(d==null?"":d.format(format()));}finally{updating=false;}}
        private void commitYear(Spinner<Integer> years){
            try {int y=Integer.parseInt(years.getEditor().getText());years.getValueFactory().setValue(Math.max(min.getYear(),Math.min(max.getYear(),y)));}
            catch(NumberFormatException ignored){}
            years.getEditor().setText(Integer.toString(years.getValue()));
        }
        private void showCalendar(){
            if(popup.isShowing() || getScene()==null)return;
            Bounds b=localToScreen(getBoundsInLocal());if(b==null)return;
            LocalDate base=getValue();if(base==null){base=LocalDate.now();if(base.isAfter(max))base=max;if(base.isBefore(min))base=min;}
            VBox card=new VBox(10);card.getStyleClass().addAll("root","modern-calendar-popup");card.getStylesheets().setAll(styles.get());
            ComboBox<Month> months=combo();months.getItems().setAll(Month.values());months.setConverter(new StringConverter<>(){public String toString(Month m){return m==null?"":m.getDisplayName(TextStyle.FULL,locale);}public Month fromString(String s){return null;}});
            Spinner<Integer> years=new Spinner<>(min.getYear(),max.getYear(),base.getYear());
            years.setEditable(true);years.setAccessibleText(english()?"Year":"Ano");years.setTooltip(new Tooltip(english()?"Type a year and press Enter":"Digite o ano e pressione Enter"));years.getStyleClass().add("modern-calendar-year");years.setPrefWidth(94);years.setMaxWidth(94);
            years.getEditor().setTextFormatter(new TextFormatter<String>(change -> change.getControlNewText().matches("[0-9]{0,4}")?change:null));
            years.getEditor().setOnAction(e->commitYear(years));
            years.getEditor().focusedProperty().addListener((o,was,is)->{if(!is)commitYear(years);});
            months.setValue(base.getMonth());months.setMaxWidth(Double.MAX_VALUE);HBox.setHgrow(months,Priority.ALWAYS);
            Button prev=new Button("‹"),next=new Button("›");prev.getStyleClass().add("modern-calendar-nav");next.getStyleClass().add("modern-calendar-nav");prev.setAccessibleText(english()?"Previous month":"Mês anterior");next.setAccessibleText(english()?"Next month":"Próximo mês");
            HBox head=new HBox(6,prev,months,years,next);head.setAlignment(Pos.CENTER);
            GridPane grid=new GridPane();grid.setHgap(4);grid.setVgap(4);
            Label selected=new Label();selected.getStyleClass().add("muted");selected.setText(base.format(format()));
            Button confirm=new Button(english()?"Confirm":"Confirmar");confirm.getStyleClass().add("primary");
            ObjectProperty<LocalDate> pending=new SimpleObjectProperty<>(getValue());
            confirm.disableProperty().bind(pending.isNull());
            HBox footer=new HBox(8,selected,confirm);footer.setAlignment(Pos.CENTER_RIGHT);HBox.setHgrow(selected,Priority.ALWAYS);selected.setMaxWidth(Double.MAX_VALUE);
            DayOfWeek first=WeekFields.of(locale).getFirstDayOfWeek();
            for(int i=0;i<7;i++){Label name=new Label(first.plus(i).getDisplayName(TextStyle.SHORT,locale));name.getStyleClass().add("modern-calendar-weekday");name.setMaxWidth(Double.MAX_VALUE);name.setAlignment(Pos.CENTER);grid.add(name,i,0);}
            Button[] cells=new Button[42];
            LocalDate[] dates=new LocalDate[42];
            for(int i=0;i<cells.length;i++){
                final int slot=i;Button cell=new Button();cells[i]=cell;cell.getStyleClass().add("modern-calendar-day");
                cell.setOnAction(e->{LocalDate date=dates[slot];if(!allowed(date))return;pending.set(date);selected.setText(date.format(format()));for(Button other:cells)other.getStyleClass().remove("selected");cell.getStyleClass().add("selected");});
                grid.add(cell,i%7,1+i/7);
            }
            DateTimeFormatter accessibleDate=DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale);
            boolean[] moving={false};
            Runnable render=()->{
                if(moving[0]||months.getValue()==null||years.getValue()==null)return;
                YearMonth ym=YearMonth.of(years.getValue(),months.getValue());
                int offset=Math.floorMod(ym.atDay(1).getDayOfWeek().getValue()-first.getValue(),7);
                LocalDate today=LocalDate.now();
                for(int i=0;i<cells.length;i++){
                    Button cell=cells[i];int day=i-offset+1;LocalDate date=day>=1&&day<=ym.lengthOfMonth()?ym.atDay(day):null;dates[i]=date;
                    cell.getStyleClass().removeAll("today","selected");cell.setVisible(date!=null);cell.setDisable(!allowed(date));
                    cell.setText(date==null?"":Integer.toString(day));cell.setAccessibleText(date==null?null:date.format(accessibleDate));
                    if(today.equals(date))cell.getStyleClass().add("today");if(date!=null&&date.equals(pending.get()))cell.getStyleClass().add("selected");
                }
                prev.setDisable(!ym.isAfter(YearMonth.from(min)));next.setDisable(!ym.isBefore(YearMonth.from(max)));
            };
            java.util.function.IntConsumer move=delta->{commitYear(years);YearMonth ym=YearMonth.of(years.getValue(),months.getValue()).plusMonths(delta);if(ym.isBefore(YearMonth.from(min))||ym.isAfter(YearMonth.from(max)))return;moving[0]=true;try{years.getValueFactory().setValue(ym.getYear());months.setValue(ym.getMonth());}finally{moving[0]=false;}render.run();};
            prev.setOnAction(e->move.accept(-1));next.setOnAction(e->move.accept(1));months.setOnAction(e->render.run());years.valueProperty().addListener((o,a,v)->render.run());
            confirm.setOnAction(e->{setValue(pending.get());popup.hide();trigger.requestFocus();});
            if(pending.get()==null)selected.setText(english()?"Choose a day":"Escolha um dia");
            card.getChildren().addAll(head,grid,new Separator(),footer);render.run();
            popup.getContent().setAll(card);popup.show(this,b.getMinX(),b.getMaxY()+6);

        }
    }
}
