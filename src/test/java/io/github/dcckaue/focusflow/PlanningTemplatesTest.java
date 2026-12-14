package io.github.dcckaue.focusflow;

public final class PlanningTemplatesTest {
    public static void main(String[] args) {
        if (PlanningTemplates.search(false, "").size()!=90 || PlanningTemplates.search(true, "").size()!=74) throw new AssertionError("Catalog size");
        if (PlanningTemplates.search(true,"ingles").stream().noneMatch(t->t.name().equals("Estudar inglês") && t.target()==15 && t.period()==GoalStore.Period.WEEKLY)) throw new AssertionError("Search and defaults");
        if (!PlanningTemplates.search(false,"zzzzzz").isEmpty()) throw new AssertionError("Empty search");
        if (PlanningTemplates.search(false, "").stream().anyMatch(t->t.target()!=0 || t.period()!=null)) throw new AssertionError("Task defaults");
        for (boolean goals : new boolean[]{false,true}) for (String category : PlanningTemplates.CATEGORIES) if (PlanningTemplates.inCategory(goals,category, "").isEmpty()) throw new AssertionError(category);
        if (PlanningTemplates.inCategory(false,"Filmes e séries","episodio").stream().noneMatch(x->x.name().equals("Assistir a um episódio"))) throw new AssertionError("Category search");
        for (boolean goals : new boolean[]{false,true}) {
            var all = PlanningTemplates.search(goals, "");
            if (all.stream().map(PlanningTemplates.Template::name).distinct().count()!=all.size()) throw new AssertionError("Duplicate names");
            for (String category : PlanningTemplates.CATEGORIES) if (PlanningTemplates.inCategory(goals,category, "").size()<7) throw new AssertionError("Sparse category: "+category);
            if (all.stream().anyMatch(x -> x.description().isBlank() || (goals && (x.target()<1 || x.target()>200 || x.period()==null)))) throw new AssertionError("Invalid template");
        }
        System.out.println("PlanningTemplatesTest OK");
    }
}
