package dev.geoverse.jgitconfig.wicket;

import static org.junit.Assert.*;

import dev.geoverse.jgitconfig.ConfigurationLifecycle;
import dev.geoverse.jgitconfig.ConfigurationPolicy;
import dev.geoverse.jgitconfig.GitConfig;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.wicket.Page;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.util.tester.FormTester;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PanelsCoverageTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    private Path root;
    private TestHost host;
    private WicketTester tester;

    @Before
    public void setUp() throws Exception {
        root = temporary.newFolder("repo").toPath();
        try (GitConfig config = GitConfig.initialize(
                root, ConfigurationPolicy.defaults(), new ConfigurationLifecycle() {})) {
            Files.writeString(root.resolve("config.xml"), "one");
            config.commit("first", new GitConfig.Identity("Test", "test@example.org"));
        }
        host = new TestHost(root);
        HistoryTestPage.host = host;
        tester = new WicketTester(new WebApplication() {
            @Override public Class<? extends Page> getHomePage() { return WebPage.class; }
        });
    }

    @After
    public void tearDown() {
        if (tester != null) tester.destroy();
    }

    @Test
    public void rendersAggregateAndSubmitsAuthorizedAndDeniedForms() {
        tester.startComponentInPage(new ConfigurationManagerPanel("manager", host));
        tester.assertNoErrorMessage();

        StatusPanel status = new StatusPanel("status", host);
        tester.startComponentInPage(status);
        FormTester form = tester.newFormTester("status:form", false);
        form.select("action", 0);
        form.submit();
        tester.assertNoErrorMessage();

        host.denied = true;
        form = tester.newFormTester("status:form", false);
        form.submit();
        tester.assertNoErrorMessage();
    }

    @Test
    public void delegatesEveryPanelActionToCoreAndHost() throws Exception {
        try (GitConfig config = host.open()) {
            StatusPanel status = render(new StatusPanel("status", host));
            assertEquals(ConfigHost.Access.READ, status.access("Refresh"));
            assertTrue(status.execute(config, "Refresh", "", "").contains("Status"));
            assertThrows(IllegalArgumentException.class, () -> status.access("bad"));

            ChangesPanel changes = render(new ChangesPanel("changes", host));
            assertEquals(ConfigHost.Access.READ, changes.access("Status"));
            assertEquals(ConfigHost.Access.WRITE, changes.access("Commit all changes"));
            assertThrows(IllegalArgumentException.class, () -> changes.access("bad"));
            assertNotNull(changes.execute(config, "Status", "", ""));
            assertNotNull(changes.execute(config, "Working diff", "", ""));
            assertNotNull(changes.execute(config, "Staged diff", "", ""));
            Files.writeString(root.resolve("config.xml"), "two");
            assertFalse(changes.execute(config, "Commit all changes", "second", "").isBlank());
            assertThrows(IllegalArgumentException.class, () -> changes.execute(config, "bad", "", ""));

            HistoryPanel history = render(new HistoryPanel("history", host));
            assertNotNull(history.execute(config, "History", "", ""));
            assertNotNull(history.execute(config, "Compare revisions", "HEAD~1", "HEAD"));
            assertEquals(ConfigHost.Access.READ, history.access("History"));
            assertThrows(IllegalArgumentException.class, () -> history.access("bad"));

            FilesPanel files = render(new FilesPanel("files", host));
            assertNotNull(files.execute(config, "List files", "", ""));
            assertEquals("two", files.execute(config, "Read file", "", "config.xml"));
            assertEquals(ConfigHost.Access.READ, files.access("Read file"));
            assertThrows(IllegalArgumentException.class, () -> files.access("bad"));

            BranchesPanel branches = render(new BranchesPanel("branches", host));
            assertNotNull(branches.execute(config, "List branches", "", ""));
            branches.execute(config, "Create branch", "feature", "HEAD");
            assertEquals("Branch activated", branches.execute(config, "Activate branch", "feature", ""));
            assertEquals(ConfigHost.Access.WRITE, branches.access("Activate branch"));
            assertThrows(IllegalArgumentException.class, () -> branches.access("bad"));

            VersionsPanel versions = render(new VersionsPanel("versions", host));
            versions.execute(config, "Create tag", "v1", "HEAD");
            assertNotNull(versions.execute(config, "List versions", "", ""));
            assertEquals(ConfigHost.Access.WRITE, versions.access("Create tag"));
            assertThrows(IllegalArgumentException.class, () -> versions.access("bad"));

            RestorePanel restore = render(new RestorePanel("restore", host));
            assertEquals("Configuration restored", restore.execute(config, "Restore as new commit", "v1", "restore"));
            assertEquals("Revision activated", restore.execute(config, "Checkout revision (detached HEAD)", "v1", ""));
            assertEquals(ConfigHost.Access.WRITE, restore.access("Restore as new commit"));
            assertThrows(IllegalArgumentException.class, () -> restore.access("bad"));

            IgnoreRulesPanel ignore = render(new IgnoreRulesPanel("ignore", host));
            assertEquals("managed", ignore.execute(config, "Show managed rules", "", ""));
            assertEquals("custom", ignore.execute(config, "Show custom rules", "", ""));
            assertEquals("Custom rules updated", ignore.execute(config, "Replace custom rules", "tmp", ""));
            assertEquals(ConfigHost.Access.WRITE, ignore.access("Replace custom rules"));
            assertThrows(IllegalArgumentException.class, () -> ignore.access("bad"));

            RemotesPanel remotes = render(new RemotesPanel("remotes", host));
            assertNotNull(remotes.execute(config, "List remotes", "", ""));
            assertEquals("Remote added", remotes.execute(config, "Add remote", "origin", root.toUri().toString()));
            assertThrows(Exception.class, () -> remotes.execute(config, "Fetch", "missing", ""));
            assertThrows(Exception.class, () -> remotes.execute(config, "Pull fast-forward", "missing", "main"));
            assertThrows(Exception.class, () -> remotes.execute(config, "Push", "missing", ""));
            assertEquals(ConfigHost.Access.REMOTE, remotes.access("Push"));
            assertThrows(IllegalArgumentException.class, () -> remotes.access("bad"));
        }
    }

    @Test
    public void userHistorySavesDiscardsSelectsAndRestoresVersions() throws Exception {
        Files.writeString(root.resolve("config.xml"), "pending");
        tester.startPage(HistoryTestPage.class);
        tester.assertNoErrorMessage();
        tester.clickLink("history:branches:0:select");
        tester.clickLink("history:versions:0:select");
        tester.clickLink("history:changesTab");
        assertTrue(tester.getLastResponseAsString().contains("<ajax-response"));
        tester.assertVisible("history:changesPanel");
        tester.clickLink("history:diffTab");
        tester.assertVisible("history:diffPanel");
        tester.clickLink("history:detailsTab");

        FormTester save = tester.newFormTester("history:save", false);
        save.setValue("message", "save catalog");
        save.setValue("confirm", true);
        save.submit();
        try (GitConfig config = host.open()) {
            assertEquals("save catalog", config.history("HEAD", 1).get(0).message());
        }

        Files.writeString(root.resolve("config.xml"), "discard me");
        tester.startPage(HistoryTestPage.class);
        FormTester discard = tester.newFormTester("history:discard", false);
        discard.setValue("confirm", true);
        discard.submit();
        assertEquals("pending", Files.readString(root.resolve("config.xml")));

        tester.startPage(HistoryTestPage.class);
        FormTester restore = tester.newFormTester("history:detailsPanel:restore", false);
        restore.setValue("confirm", true);
        restore.submit();
        try (GitConfig config = host.open()) {
            assertTrue(config.history("HEAD", 1).get(0).message().startsWith("Restore saved version:"));
        }

        host.denied = true;
        tester.startPage(HistoryTestPage.class);
        tester.assertNoErrorMessage();
    }

    private <T extends OperationPanel> T render(T panel) {
        tester.startComponentInPage(panel);
        tester.assertNoErrorMessage();
        return panel;
    }

    public static final class HistoryTestPage extends WebPage {
        private static TestHost host;

        public HistoryTestPage() {
            add(new ConfigurationHistoryPanel("history", host));
        }
    }

    private static final class TestHost implements ConfigHost {
        private static final long serialVersionUID = 1L;
        private final String root;
        private boolean denied;

        TestHost(Path root) { this.root = root.toString(); }

        @Override public void authorize(Access access) {
            if (denied) throw new SecurityException("denied");
        }

        @Override public GitConfig open() throws Exception {
            return GitConfig.open(Path.of(root), ConfigurationPolicy.defaults(), new ConfigurationLifecycle() {});
        }

        @Override public GitConfig.Identity identity() {
            return new GitConfig.Identity("Test", "test@example.org");
        }

        @Override public boolean canReadFile(String path) { return true; }
        @Override public boolean canReadDiff() { return true; }
        @Override public List<String> customIgnoreRules() { return List.of("custom"); }
        @Override public List<String> managedIgnoreRules() { return List.of("managed"); }
    }
}
