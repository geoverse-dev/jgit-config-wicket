package dev.geoverse.jgitconfig.wicket;

import dev.geoverse.jgitconfig.GitConfig;
import java.io.Serializable;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.apache.wicket.markup.html.WebMarkupContainer;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.CheckBox;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.form.TextField;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.AjaxLink;
import org.apache.wicket.markup.html.list.ListItem;
import org.apache.wicket.markup.html.list.ListView;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.AttributeModifier;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.request.resource.PackageResourceReference;
import org.apache.wicket.model.Model;
import org.apache.wicket.model.IModel;

/** User-oriented saved configuration history. Git terminology belongs in diagnostics, not here. */
public final class ConfigurationHistoryPanel extends Panel {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private final ConfigHost host;
    public enum Mode { BASIC, ADVANCED }

    public record BranchView(String name, boolean active) implements Serializable {}
    public record VersionView(String id, String message, String author, String date) implements Serializable {}

    public ConfigurationHistoryPanel(String id, ConfigHost host) { this(id, host, Mode.BASIC); }

    public ConfigurationHistoryPanel(String id, ConfigHost host, Mode mode) {
        super(id);
        this.host = host;
        add(new ConfigurationReviewPanel("review",host));
        setOutputMarkupId(true);
        Snapshot snapshot = load("HEAD");
        add(AttributeModifier.replace("class", "cfg-history "
                + (mode == Mode.ADVANCED ? "cfg-advanced" : "cfg-basic")
                + (snapshot.changes.isEmpty() ? " cfg-is-clean" : " cfg-has-pending")));
        IModel<List<VersionView>> versions = Model.ofList(new ArrayList<>(snapshot.versions));
        Model<String> selectedBranch = Model.of(snapshot.activeBranch);
        Model<String> selectedId = Model.of(snapshot.versions.isEmpty() ? "" : snapshot.versions.get(0).id());
        Model<String> selectedMessage = Model.of(snapshot.versions.isEmpty() ? "Select a saved version" : snapshot.versions.get(0).message());
        Model<String> selectedMeta = Model.of(snapshot.versions.isEmpty() ? "" : metadata(snapshot.versions.get(0)));
        Detail initialDetail = loadDetail(selectedId.getObject());
        IModel<List<String>> selectedChanges = Model.ofList(new ArrayList<>(initialDetail.changes));
        Model<String> selectedChangeSummary = Model.of(initialDetail.summary);
        Model<String> selectedDiff = Model.of(initialDetail.diff);
        DetailUpdater updateDetail = revision -> {
            Detail detail = loadDetail(revision);
            selectedChanges.setObject(new ArrayList<>(detail.changes));
            selectedChangeSummary.setObject(detail.summary);
            selectedDiff.setObject(detail.diff);
        };

        add(new Label("notice", Model.of(snapshot.error)));
        add(new Label("activeBranch", selectedBranch));
        add(new Label("historyBranch", selectedBranch));
        add(new Label("pendingSummary", Model.of(snapshot.changes.isEmpty()
                ? "All catalog changes are saved."
                : snapshot.changes.size() + " catalog changes are waiting to be saved.")));
        add(new ListView<String>("changes", Model.ofList(snapshot.changes)) {
            @Override protected void populateItem(ListItem<String> item) { item.add(new Label("change", item.getModel())); }
        });
        add(new ListView<BranchView>("branches", Model.ofList(snapshot.branches)) {
            @Override protected void populateItem(ListItem<BranchView> item) {
                BranchView branch = item.getModelObject();
                AjaxLink<Void> select = new AjaxLink<>("select") {
                    @Override public void onClick(AjaxRequestTarget target) {
                        selectedBranch.setObject(branch.name());
                        Snapshot branchSnapshot = load(branch.name());
                        versions.setObject(new ArrayList<>(branchSnapshot.versions));
                        selectedMessage.setObject(branchSnapshot.versions.isEmpty() ? "No saved versions" : branchSnapshot.versions.get(0).message());
                        selectedMeta.setObject(branchSnapshot.versions.isEmpty() ? "" : metadata(branchSnapshot.versions.get(0)));
                        selectedId.setObject(branchSnapshot.versions.isEmpty() ? "" : branchSnapshot.versions.get(0).id());
                        updateDetail.accept(selectedId.getObject());
                        target.add(ConfigurationHistoryPanel.this);
                    }
                };
                select.add(new Label("name", branch.name()));
                item.add(select, new Label("active", branch.active() ? "Active" : ""));
            }
        });
        add(new ListView<VersionView>("versions", versions) {
            @Override protected void populateItem(ListItem<VersionView> item) {
                VersionView version = item.getModelObject();
                AjaxLink<Void> select = new AjaxLink<>("select") {
                    @Override public void onClick(AjaxRequestTarget target) {
                        selectedMessage.setObject(version.message());
                        selectedMeta.setObject(metadata(version));
                        selectedId.setObject(version.id());
                        updateDetail.accept(version.id());
                        target.add(ConfigurationHistoryPanel.this);
                    }
                };
                select.add(new Label("message", version.message()), new Label("meta", metadata(version)), new Label("identifier", shortId(version.id())));
                item.add(select);
            }
        });
        WebMarkupContainer detailsPanel = new WebMarkupContainer("detailsPanel");
        detailsPanel.add(new Label("selectedMessage", selectedMessage));
        detailsPanel.add(new Label("selectedMeta", selectedMeta));
        detailsPanel.add(new Label("selectedId", selectedId.map(ConfigurationHistoryPanel::shortId)));
        detailsPanel.add(restoreForm("restore", selectedId, selectedMessage));
        WebMarkupContainer changesPanel = new WebMarkupContainer("changesPanel");
        changesPanel.add(new Label("selectedChangeSummary", selectedChangeSummary));
        changesPanel.add(new ListView<String>("selectedChanges", selectedChanges) {
            @Override protected void populateItem(ListItem<String> item) { item.add(new Label("selectedChange", item.getModel())); }
        });
        WebMarkupContainer diffPanel = new WebMarkupContainer("diffPanel");
        diffPanel.add(new Label("selectedDiff", selectedDiff));
        changesPanel.setVisible(false);
        diffPanel.setVisible(false);
        detailsPanel.setOutputMarkupPlaceholderTag(true);
        changesPanel.setOutputMarkupPlaceholderTag(true);
        diffPanel.setOutputMarkupPlaceholderTag(true);
        add(detailsPanel, changesPanel, diffPanel);
        add(tab("detailsTab", detailsPanel, changesPanel, diffPanel), tab("changesTab", changesPanel, detailsPanel, diffPanel), tab("diffTab", diffPanel, detailsPanel, changesPanel));
        Form<Void> save = saveForm("save");
        Form<Void> discard = discardForm("discard");
        save.setVisible(!snapshot.changes.isEmpty());
        discard.setVisible(!snapshot.changes.isEmpty());
        add(save, discard);
    }

    @Override protected void onConfigure() {
        super.onConfigure();
        try { host.authorize(ConfigHost.Access.READ); }
        catch (Exception denied) {
            for (var child : this) child.setVisible(false);
            get("notice").setVisible(true).setDefaultModelObject("Configuration history is temporarily unavailable.");
        }
    }
    private AjaxLink<Void> tab(String id, WebMarkupContainer show, WebMarkupContainer hideA, WebMarkupContainer hideB) {
        return new AjaxLink<>(id) { @Override public void onClick(AjaxRequestTarget target) {
            try {host.authorize(ConfigHost.Access.READ);show.setVisible(true);hideA.setVisible(false);hideB.setVisible(false);target.add(show,hideA,hideB);}
            catch(Exception denied){error(host.failureMessage(denied));}
        } };
    }

    @Override public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(CssHeaderItem.forReference(new PackageResourceReference(ConfigurationHistoryPanel.class, "ConfigurationHistoryPanel.css")));
    }

    private Form<Void> saveForm(String id) {
        Model<String> message = Model.of("");
        Model<Boolean> confirm = Model.of(false);
        Form<Void> form = new Form<>(id) {
            @Override protected void onSubmit() {
                if (!Boolean.TRUE.equals(confirm.getObject())) { error("Confirm before saving the version."); return; }
                try {
                    host.authorize(ConfigHost.Access.WRITE);
                    try (GitConfig config = host.open()) { config.commit(message.getObject(), host.identity()); }
                    setResponsePage(getPage().getClass());
                } catch (Exception e) { error(host.failureMessage(e)); }
            }
        };
        form.add(new TextField<>("message", message).setRequired(true), new CheckBox("confirm", confirm));
        return form;
    }

    private Form<Void> discardForm(String id) {
        Model<Boolean> confirm = Model.of(false);
        Form<Void> form = new Form<>(id) {
            @Override protected void onSubmit() {
                if (!Boolean.TRUE.equals(confirm.getObject())) { error("Confirm before discarding changes."); return; }
                try {
                    host.authorize(ConfigHost.Access.WRITE);
                    try (GitConfig config = host.open()) { host.discardChanges(config); }
                    setResponsePage(getPage().getClass());
                } catch (Exception e) { error("Pending changes could not be discarded."); }
            }
        };
        form.add(new CheckBox("confirm", confirm));
        return form;
    }

    private Form<Void> restoreForm(String id, Model<String> selectedId, Model<String> selectedMessage) {
        Model<Boolean> confirm = Model.of(false);
        Form<Void> form = new Form<>(id) {
            @Override protected void onSubmit() {
                if (!Boolean.TRUE.equals(confirm.getObject())) { error("Confirm before restoring this version."); return; }
                try {
                    host.authorize(ConfigHost.Access.WRITE);
                    try (GitConfig config = host.open()) {
                        if (selectedId.getObject() == null || selectedId.getObject().isBlank()) throw new IllegalStateException("No selected version");
                        host.restore(config,selectedId.getObject(), "Restore saved version: " + selectedMessage.getObject());
                    }
                    setResponsePage(getPage().getClass());
                } catch (Exception e) { error("The selected version could not be restored. Save or discard pending changes first."); }
            }
        };
        form.add(new CheckBox("confirm", confirm));
        return form;
    }

    private Snapshot load(String ref) {
        try {
            host.authorize(ConfigHost.Access.READ);
            try (GitConfig config = host.open()) {
                GitConfig.Status status = config.status();
                List<String> changes = status.changes().stream()
                        .map(change -> label(change.kind()) + ": " + host.describePath(change.path())).toList();
                List<BranchView> branches = config.branches().stream()
                        .map(branch -> new BranchView(branch.name(), branch.name().equals(status.repository().branch()))).toList();
                List<VersionView> history = config.history(ref, 200).stream()
                        .map(commit -> new VersionView(commit.id(), commit.message(), commit.author(), DATE.format(commit.date()))).toList();
                return new Snapshot(status.repository().branch(), branches, changes, history, "");
            }
        } catch (Exception e) {
            return new Snapshot("Unavailable", List.of(), List.of(), List.of(), "Configuration history is temporarily unavailable.");
        }
    }

    private Detail loadDetail(String revision) {
        if (revision == null || revision.isBlank()) return new Detail(List.of(), "No saved version selected.", "No diff available.");
        try {
            host.authorize(ConfigHost.Access.READ);
            try (GitConfig config = host.open()) {
                List<GitConfig.RevisionChange> raw = config.revisionChanges(revision);
                long added = raw.stream().filter(change -> change.kind().equals("ADD")).count();
                long modified = raw.stream().filter(change -> change.kind().equals("MODIFY")).count();
                long removed = raw.stream().filter(change -> change.kind().equals("DELETE")).count();
                List<String> changes = raw.stream().map(change -> changeLabel(change.kind()) + " · " + host.describePath(change.path())).toList();
                String summary = raw.size() + " changed files · " + added + " added, " + modified + " modified, " + removed + " removed";
                String diff = host.canReadDiff() ? bounded(config.revisionDiff(revision)) : host.previewRevision(config,revision);
                return new Detail(changes, summary, diff);
            }
        } catch (Exception e) {
            return new Detail(List.of(), "Changes are temporarily unavailable.", "Diff is temporarily unavailable.");
        }
    }

    private static String changeLabel(String kind) { return switch (kind) { case "ADD" -> "Added"; case "DELETE" -> "Removed"; case "RENAME" -> "Renamed"; case "COPY" -> "Copied"; default -> "Modified"; }; }
    private static String bounded(String value) { return value.length() > 100000 ? value.substring(0, 100000) + "\n[truncated]" : value; }

    private static String label(String kind) {
        return switch (kind) {
            case "UNTRACKED", "STAGED_ADD" -> "New";
            case "DELETE", "STAGED_DELETE" -> "Removed";
            case "CONFLICT" -> "Needs attention";
            default -> "Modified";
        };
    }

    private static String metadata(VersionView version) { return version.author() + " · " + version.date(); }
    private static String shortId(String id) { return id == null || id.length() < 8 ? id : id.substring(0, 8); }
    private record Snapshot(String activeBranch, List<BranchView> branches, List<String> changes, List<VersionView> versions, String error) {}
    private record Detail(List<String> changes, String summary, String diff) {}
    @FunctionalInterface private interface DetailUpdater extends Serializable { void accept(String revision); }
}
