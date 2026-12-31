package dev.geoverse.jgitconfig.wicket;

import dev.geoverse.jgitconfig.GitConfig;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.markup.html.form.CheckBox;
import org.apache.wicket.markup.html.form.Form;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.model.Model;
import org.apache.wicket.markup.head.CssHeaderItem;
import org.apache.wicket.markup.head.IHeaderResponse;
import org.apache.wicket.request.resource.PackageResourceReference;

/** Optional synchronization of the host's local repository with its configured remote. */
public final class SynchronizationPanel extends Panel {
    private final ConfigHost host;
    @FunctionalInterface public interface ActivationListener extends java.io.Serializable { void applied(); }
    private final ActivationListener activationListener;

    public SynchronizationPanel(String id, ConfigHost host) {
        this(id,host,()->{});
    }

    public SynchronizationPanel(String id, ConfigHost host, ActivationListener activationListener) {
        super(id);
        this.host = host;
        this.activationListener = activationListener;
        setOutputMarkupId(true);
        Model<String> status = Model.of(summary());
        Model<String> result = Model.of("");
        add(new Label("status", status), new Label("result", result));
        add(action("check", ConfigHost.Access.FETCH, status, result));
        add(action("publish", ConfigHost.Access.PUBLISH, status, result));
        add(action("update", ConfigHost.Access.UPDATE, status, result));
    }

    private Form<Void> action(String id, ConfigHost.Access access, Model<String> status, Model<String> result) {
        Model<Boolean> confirmed = Model.of(false);
        Form<Void> form = new Form<>(id) {
            @Override protected void onSubmit() {
                try {
                    host.authorize(access);
                    if (!Boolean.TRUE.equals(confirmed.getObject())) {
                        result.setObject("Confirm the selected action first.");
                        return;
                    }
                    String remote = host.configuredRemote();
                    if (remote == null) throw new IllegalStateException();
                    try (GitConfig config = host.open()) {
                        if (access == ConfigHost.Access.FETCH) host.fetch(config, remote);
                        else if (access == ConfigHost.Access.PUBLISH) host.publish(config, remote);
                        else host.updateFromRemote(config, remote, config.info().branch());
                    }
                    status.setObject(summary());
                    result.setObject(access == ConfigHost.Access.FETCH ? "Remote checked; the active catalog has not changed."
                            : access == ConfigHost.Access.PUBLISH ? "Saved versions published."
                            : host.activationPending()?"Remote update queued; reload and verification are pending.":"Remote update applied. Verify the catalog and map services before ending maintenance.");
                    if(access == ConfigHost.Access.UPDATE) activationListener.applied();
                } catch (Exception e) {
                    result.setObject("Synchronization could not be completed. Check permissions, remote configuration and maintenance status. For an update, also check pending changes and branch divergence.");
                } finally { confirmed.setObject(false); }
            }
            @Override protected void onConfigure() {
                super.onConfigure();
                try { host.authorize(access); setVisible(host.configuredRemote() != null); }
                catch (Exception e) { setVisible(false); }
            }
        };
        form.add(new CheckBox("confirm", confirmed));
        return form;
    }

    @Override public void renderHead(IHeaderResponse response) {
        super.renderHead(response);
        response.render(CssHeaderItem.forReference(new PackageResourceReference(SynchronizationPanel.class,"SynchronizationPanel.css")));
    }

    private String summary() {
        try {
            host.authorize(ConfigHost.Access.READ);
            String remote = host.configuredRemote();
            if (remote == null) return "Local repository. Remote synchronization is optional and is not configured.";
            try (GitConfig config = host.open()) {
                if (config.remotes().stream().noneMatch(r -> remote.equals(r.name()))) return "Remote configured. Check it to compare saved versions.";
                GitConfig.RemoteState state = host.remoteState(config,remote);
                if (state.remoteCommit() == null) return "No remote version recorded. Check the remote or publish the saved local versions.";
                if (state.ahead() > 0 && state.behind() > 0) return "Local and remote versions have diverged. Administrator attention is required.";
                if (state.behind() > 0) return "Remote updates available. Apply them during maintenance.";
                if (state.ahead() > 0) return "Saved locally; versions are waiting to be published.";
                return "Saved versions match the last observed remote state. Check the remote to refresh.";
            }
        } catch (Exception e) { return "Synchronization status unavailable. Local catalog history remains available."; }
    }
}
