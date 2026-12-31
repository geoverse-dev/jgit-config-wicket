package dev.geoverse.jgitconfig.wicket;

import dev.geoverse.jgitconfig.ConfigurationSnapshot;
import dev.geoverse.jgitconfig.ValidationReport;
import java.util.List;
import org.apache.wicket.ajax.AjaxRequestTarget;
import org.apache.wicket.ajax.markup.html.AjaxLink;
import org.apache.wicket.ajax.markup.html.form.AjaxButton;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.DropDownChoice;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.link.ResourceLink;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.Model;

/** Safe review uses validated snapshots, never the unrestricted raw Git diff API. */
public final class ConfigurationReviewPanel extends Panel {
    private final ConfigHost host;
    public ConfigurationReviewPanel(String id, ConfigHost host) {
        super(id); this.host = host; setOutputMarkupId(true);
        List<String> versions;
        try {
            host.authorize(ConfigHost.Access.READ);
            try (var config = host.open()) { versions = config.history("HEAD", 200).stream().map(commit -> commit.id()).toList(); }
        } catch (Exception unavailable) { versions = List.of(); }
        var from = Model.of(versions.isEmpty() ? "" : versions.get(0));
        var to = Model.of(from.getObject());
        var result = Model.of("Select versions to compare, or review pending changes before saving.");
        var preview = Model.of("");
        add(new Label("result", result), new Label("preview", preview));
        add(new AjaxLink<Void>("pending") {
            @Override public void onClick(AjaxRequestTarget target) {
                try {
                    host.authorize(ConfigHost.Access.READ);
                    try (var config = host.open()) {
                        var before = config.info().commit() == null ? ConfigurationSnapshot.empty() : config.snapshot("HEAD");
                        var candidate = config.candidateSnapshot();
                        result.setObject(report(config.validateCandidate()) + summary(before, candidate));
                        preview.setObject(before.preview(candidate, host::canPreviewFile));
                    }
                } catch (Exception failure) { result.setObject(host.failureMessage(failure)); preview.setObject(""); }
                target.add(ConfigurationReviewPanel.this);
            }
        });
        Form<Void> compare = new Form<>("compare");
        compare.add(new DropDownChoice<>("from", from, versions).setRequired(true), new DropDownChoice<>("to", to, versions).setRequired(true));
        compare.add(new AjaxButton("review") {
            @Override protected void onSubmit(AjaxRequestTarget target) {
                try {
                    host.authorize(ConfigHost.Access.READ);
                    try (var config = host.open()) {
                        var before = config.snapshot(from.getObject()); var after = config.snapshot(to.getObject());
                        result.setObject(report(config.validateRevision(to.getObject())) + summary(before, after));
                        preview.setObject(before.preview(after, host::canPreviewFile));
                    }
                } catch (Exception failure) { result.setObject(host.failureMessage(failure)); preview.setObject(""); }
                target.add(ConfigurationReviewPanel.this);
            }
        });
        compare.add(new ResourceLink<Void>("download", new SnapshotDownload(host, to)).setVisible(!versions.isEmpty()));
        add(compare);
    }
    private static String report(ValidationReport report) {
        return (report.accepted() ? "Validation accepted.\n" : "Validation blocked.\n")
                + String.join("\n", report.blockers().stream().map(value -> "BLOCKER: " + value).toList()) + "\n"
                + String.join("\n", report.warnings().stream().map(value -> "WARNING: " + value).toList()) + "\n";
    }
    private String summary(ConfigurationSnapshot before, ConfigurationSnapshot after) {
        var changes = before.compare(after);
        var lines = changes.stream().limit(200).map(change -> change.kind() + " · " + host.describePath(change.path())).toList();
        return changes.size() + " changed catalog files\n" + String.join("\n", lines)
                + (changes.size() > 200 ? "\n[remaining paths omitted]" : "");
    }
    @Override protected void onConfigure() {
        super.onConfigure();
        try {host.authorize(ConfigHost.Access.READ);get("compare").setVisible(true);get("pending").setVisible(true);}
        catch(Exception denied){
            get("result").setDefaultModelObject(host.failureMessage(denied));get("preview").setDefaultModelObject("");
            get("compare").setVisible(false);get("pending").setVisible(false);
        }
    }
}
