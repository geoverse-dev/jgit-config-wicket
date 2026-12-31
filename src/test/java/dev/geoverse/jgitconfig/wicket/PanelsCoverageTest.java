package dev.geoverse.jgitconfig.wicket;

import static org.junit.Assert.*;

import dev.geoverse.jgitconfig.ConfigurationLifecycle;
import dev.geoverse.jgitconfig.ConfigurationPolicy;
import dev.geoverse.jgitconfig.GitConfig;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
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
    public void everyDeclaredActionHasTheExpectedAccessLevel() {
        StatusPanel status = new StatusPanel("status", host);
        assertEquals(ConfigHost.Access.READ, status.access("Refresh"));

        ChangesPanel changes = new ChangesPanel("changes", host);
        assertEquals(ConfigHost.Access.READ, changes.access("Status"));
        assertEquals(ConfigHost.Access.READ, changes.access("Working diff"));
        assertEquals(ConfigHost.Access.READ, changes.access("Staged diff"));
        assertEquals(ConfigHost.Access.WRITE, changes.access("Commit all changes"));

        HistoryPanel history = new HistoryPanel("history", host);
        assertEquals(ConfigHost.Access.READ, history.access("History"));
        assertEquals(ConfigHost.Access.READ, history.access("Compare revisions"));

        FilesPanel files = new FilesPanel("files", host);
        assertEquals(ConfigHost.Access.READ, files.access("List files"));
        assertEquals(ConfigHost.Access.READ, files.access("Read file"));

        BranchesPanel branches = new BranchesPanel("branches", host);
        assertEquals(ConfigHost.Access.READ, branches.access("List branches"));
        assertEquals(ConfigHost.Access.WRITE, branches.access("Create branch"));
        assertEquals(ConfigHost.Access.WRITE, branches.access("Activate branch"));

        VersionsPanel versions = new VersionsPanel("versions", host);
        assertEquals(ConfigHost.Access.READ, versions.access("List versions"));
        assertEquals(ConfigHost.Access.WRITE, versions.access("Create tag"));

        RestorePanel restore = new RestorePanel("restore", host);
        assertEquals(ConfigHost.Access.WRITE, restore.access("Checkout revision (detached HEAD)"));
        assertEquals(ConfigHost.Access.WRITE, restore.access("Restore as new commit"));

        IgnoreRulesPanel ignore = new IgnoreRulesPanel("ignore", host);
        assertEquals(ConfigHost.Access.READ, ignore.access("Show managed rules"));
        assertEquals(ConfigHost.Access.READ, ignore.access("Show custom rules"));
        assertEquals(ConfigHost.Access.WRITE, ignore.access("Replace custom rules"));

        RemotesPanel remotes = new RemotesPanel("remotes", host);
        assertEquals(ConfigHost.Access.READ, remotes.access("List remotes"));
        assertEquals(ConfigHost.Access.REMOTE, remotes.access("Add remote"));
        assertEquals(ConfigHost.Access.FETCH, remotes.access("Fetch"));
        assertEquals(ConfigHost.Access.UPDATE, remotes.access("Pull fast-forward"));
        assertEquals(ConfigHost.Access.PUBLISH, remotes.access("Push"));
    }

    @Test
    public void historyMutationsRequireExplicitConfirmation() throws Exception {
        Files.writeString(root.resolve("config.xml"), "pending");
        tester.startPage(HistoryTestPage.class);

        FormTester save = tester.newFormTester("history:save", false);
        save.setValue("message", "not saved");
        save.submit();
        tester.assertErrorMessages("Confirm before saving the version.");

        tester.startPage(HistoryTestPage.class);
        FormTester discard = tester.newFormTester("history:discard", false);
        discard.submit();
        tester.assertErrorMessages("Confirm before discarding changes.");

        tester.startPage(HistoryTestPage.class);
        FormTester restore = tester.newFormTester("history:detailsPanel:restore", false);
        restore.submit();
        tester.assertErrorMessages("Confirm before restoring this version.");
    }

    @Test
    public void cleanAndUnavailableHistoriesRenderSafeStates() throws Exception {
        tester.startPage(HistoryTestPage.class);
        tester.assertInvisible("history:save");
        tester.assertInvisible("history:discard");
        assertTrue(tester.getLastResponseAsString().contains("All catalog changes are saved."));

        host.denied = true;
        tester.startPage(HistoryTestPage.class);
        assertTrue(tester.getLastResponseAsString().contains("Configuration history is temporarily unavailable."));
    }

    @Test
    public void emptyRepositoryRendersWithoutASelectedVersion() throws Exception {
        Path empty = temporary.newFolder("empty-repo").toPath();
        try (GitConfig ignored = GitConfig.initialize(empty, ConfigurationPolicy.defaults(), new ConfigurationLifecycle() {})) {}
        host = new TestHost(empty);
        HistoryTestPage.host = host;
        tester.startPage(HistoryTestPage.class);
        tester.assertNoErrorMessage();
        assertTrue(tester.getLastResponseAsString().contains("Select a saved version"));
    }

    @Test
    public void authorizedMutationFailureIsReportedWithoutLeakingTheCause() throws Exception {
        Files.writeString(root.resolve("config.xml"), "pending");
        tester.startPage(HistoryTestPage.class);
        host.denied = true;
        FormTester save = tester.newFormTester("history:save", false);
        save.setValue("message", "denied");
        save.setValue("confirm", true);
        save.submit();
        tester.assertErrorMessages("The action is not permitted. Check authorization, maintenance and remote settings.");
    }

    @Test
    public void invalidExecuteActionsAreRejectedByEveryPanel() throws Exception {
        try (GitConfig config = host.open()) {
            assertThrows(IllegalArgumentException.class, () -> new StatusPanel("p", host).execute(config, "bad", "", ""));
            assertThrows(IllegalArgumentException.class, () -> new HistoryPanel("p", host).execute(config, "bad", "", ""));
            assertThrows(IllegalArgumentException.class, () -> new FilesPanel("p", host).execute(config, "bad", "", ""));
            assertThrows(IllegalArgumentException.class, () -> new BranchesPanel("p", host).execute(config, "bad", "", ""));
            assertThrows(IllegalArgumentException.class, () -> new VersionsPanel("p", host).execute(config, "bad", "", ""));
            assertThrows(IllegalArgumentException.class, () -> new RestorePanel("p", host).execute(config, "bad", "", ""));
            assertThrows(IllegalArgumentException.class, () -> new IgnoreRulesPanel("p", host).execute(config, "bad", "", ""));
            assertThrows(IllegalArgumentException.class, () -> new RemotesPanel("p", host).execute(config, "bad", "", ""));
        }
    }

    @Test
    public void operationFormRequiresConfirmationAndBoundsLargeOutput() throws Exception {
        Files.writeString(root.resolve("config.xml"), "x".repeat(110_000));
        ChangesPanel panel = new ChangesPanel("changes", host);
        tester.startComponentInPage(panel);
        FormTester form = tester.newFormTester("changes:form", false);
        form.select("action", 3);
        form.submit();
        tester.assertLabel("changes:result", "Confirmation required");

        tester.startComponentInPage(new ChangesPanel("changes", host));
        form = tester.newFormTester("changes:form", false);
        form.select("action", 1);
        form.submit();
        assertTrue(tester.getComponentFromLastRenderedPage("changes:result").getDefaultModelObjectAsString().endsWith("[truncated]"));
    }

    @Test
    public void advancedHistoryRendersInactiveBranchesAndProtectedDiff() throws Exception {
        try (GitConfig config = host.open()) { config.createBranch("feature", "HEAD"); }
        host.allowDiff = false;
        host.allowFile = false;
        tester.startComponentInPage(new ConfigurationHistoryPanel("history", host, ConfigurationHistoryPanel.Mode.ADVANCED));
        String response = tester.getLastResponseAsString();
        assertTrue(response.contains("cfg-advanced"));
        assertTrue(response.contains("feature"));
        tester.clickLink("history:diffTab");
        assertTrue(tester.getLastResponseAsString().contains("Content omitted by preview policy"));
    }

    @Test
    public void historyClassifiesAddedRemovedAndLargeRevisionContent() throws Exception {
        Files.writeString(root.resolve("config.xml"), "x".repeat(110_000));
        try (GitConfig config = host.open()) { config.commit("large", host.identity()); }
        tester.startPage(HistoryTestPage.class);
        tester.clickLink("history:diffTab");
        assertTrue(tester.getLastResponseAsString().contains("[truncated]"));

        Files.delete(root.resolve("config.xml"));
        try (GitConfig config = host.open()) { config.commit("removed", host.identity()); }
        tester.startPage(HistoryTestPage.class);
        tester.clickLink("history:changesTab");
        assertTrue(tester.getLastResponseAsString().contains("Removed"));

        Files.writeString(root.resolve("new.xml"), "new");
        tester.startPage(HistoryTestPage.class);
        assertTrue(tester.getLastResponseAsString().contains("New: new.xml"));
    }

    @Test
    public void emptyRepositoryRejectsConfirmedRestore() throws Exception {
        Path empty = temporary.newFolder("empty-restore").toPath();
        try (GitConfig ignored = GitConfig.initialize(empty, ConfigurationPolicy.defaults(), new ConfigurationLifecycle() {})) {}
        host = new TestHost(empty);
        HistoryTestPage.host = host;
        tester.startPage(HistoryTestPage.class);
        FormTester restore = tester.newFormTester("history:detailsPanel:restore", false);
        restore.setValue("confirm", true);
        restore.submit();
        tester.assertErrorMessages("The selected version could not be restored. Save or discard pending changes first.");
    }

    @Test
    public void statusPanelRefreshesRepositoryState() throws Exception {
        try (GitConfig config = host.open()) {
            StatusPanel panel = render(new StatusPanel("status", host));
            assertEquals(ConfigHost.Access.READ, panel.access("Refresh"));
            assertTrue(panel.execute(config, "Refresh", "", "").contains("Status"));
            assertThrows(IllegalArgumentException.class, () -> panel.access("unknown"));
        }
    }

    @Test
    public void changesPanelReadsDiffsAndCommitsPendingFiles() throws Exception {
        try (GitConfig config = host.open()) {
            ChangesPanel panel = render(new ChangesPanel("changes", host));
            assertNotNull(panel.execute(config, "Status", "", ""));
            assertNotNull(panel.execute(config, "Working diff", "", ""));
            assertNotNull(panel.execute(config, "Staged diff", "", ""));
            Files.writeString(root.resolve("config.xml"), "changed");
            assertFalse(panel.execute(config, "Commit all changes", "focused commit", "").isBlank());
            assertEquals("focused commit", config.history("HEAD", 1).get(0).message());
        }
    }

    @Test
    public void changesPanelProtectsWorkingAndStagedDiffs() throws Exception {
        host.allowDiff = false;
        try (GitConfig config = host.open()) {
            ChangesPanel panel = new ChangesPanel("changes", host);
            assertThrows(SecurityException.class, () -> panel.execute(config, "Working diff", "", ""));
            assertThrows(SecurityException.class, () -> panel.execute(config, "Staged diff", "", ""));
        }
    }

    @Test
    public void historyPanelComparesOnlyWhenDiffAccessIsAllowed() throws Exception {
        try (GitConfig config = host.open()) {
            HistoryPanel panel = new HistoryPanel("history", host);
            assertNotNull(panel.execute(config, "History", "", ""));
            assertNotNull(panel.execute(config, "Compare revisions", "HEAD", "HEAD"));
            host.allowDiff = false;
            assertThrows(SecurityException.class, () -> panel.execute(config, "Compare revisions", "HEAD", "HEAD"));
        }
    }

    @Test
    public void filesPanelAppliesHostFileAuthorization() throws Exception {
        try (GitConfig config = host.open()) {
            FilesPanel panel = new FilesPanel("files", host);
            assertTrue(panel.execute(config, "List files", "", "").contains("config.xml"));
            assertEquals("one", panel.execute(config, "Read file", "HEAD", "config.xml"));
            host.allowFile = false;
            assertThrows(SecurityException.class, () -> panel.execute(config, "Read file", "HEAD", "config.xml"));
        }
    }

    @Test
    public void branchesPanelCreatesAndActivatesBranch() throws Exception {
        try (GitConfig config = host.open()) {
            BranchesPanel panel = new BranchesPanel("branches", host);
            assertTrue(panel.execute(config, "List branches", "", "").contains("main"));
            assertEquals("Branch created", panel.execute(config, "Create branch", "feature", "HEAD"));
            assertEquals("Branch activated", panel.execute(config, "Activate branch", "feature", ""));
            assertEquals("feature", config.status().repository().branch());
        }
    }

    @Test
    public void versionsPanelCreatesNamedVersion() throws Exception {
        try (GitConfig config = host.open()) {
            VersionsPanel panel = new VersionsPanel("versions", host);
            assertEquals("Version created", panel.execute(config, "Create tag", "release-test", ""));
            assertTrue(panel.execute(config, "List versions", "", "").contains("release-test"));
        }
    }

    @Test
    public void ignoreRulesPanelSeparatesHostAndRepositoryRules() throws Exception {
        try (GitConfig config = host.open()) {
            IgnoreRulesPanel panel = new IgnoreRulesPanel("ignore", host);
            assertEquals("managed", panel.execute(config, "Show managed rules", "", ""));
            assertEquals("custom", panel.execute(config, "Show custom rules", "", ""));
            assertEquals("Custom rules updated", panel.execute(config, "Replace custom rules", "tmp\nlogs", ""));
            assertTrue(Files.readString(root.resolve(".gitignore")).contains("tmp"));
        }
    }

    @Test
    public void pendingPathDescriptionsAreMarkupEscaped() throws Exception {
        Files.writeString(root.resolve("config.xml"), "pending");
        host.pathDescription = "<script>alert('unsafe')</script>";
        tester.startPage(HistoryTestPage.class);
        String response = tester.getLastResponseAsString();
        assertFalse(response.contains(host.pathDescription));
        assertTrue(response.contains("&lt;script&gt;"));
    }

    @Test
    public void historyPanelCanBeSerializedWithoutAnOpenRepository() throws Exception {
        ConfigurationHistoryPanel panel = new ConfigurationHistoryPanel("history", host);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(panel);
        }
        assertTrue(bytes.size() > 0);
    }

    @Test
    public void deniedDiscardReportsSafeMessage() throws Exception {
        Files.writeString(root.resolve("config.xml"), "pending");
        tester.startPage(HistoryTestPage.class);
        host.denied = true;
        FormTester discard = tester.newFormTester("history:discard", false);
        discard.setValue("confirm", true);
        discard.submit();
        tester.assertErrorMessages("Pending changes could not be discarded.");
        assertEquals("pending", Files.readString(root.resolve("config.xml")));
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
            assertEquals(ConfigHost.Access.PUBLISH, remotes.access("Push"));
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

    @Test public void staleReadTabsAndRendersDoNotExposePreviouslyAuthorizedContent() throws Exception {
        Files.writeString(root.resolve("config.xml"),"ADMIN_ONLY_CATALOG_VALUE");
        try(var config=host.open()){config.commit("changed",host.identity());}
        tester.startPage(HistoryTestPage.class);tester.clickLink("history:diffTab");
        assertTrue(tester.getLastResponseAsString().contains("ADMIN_ONLY_CATALOG_VALUE"));
        host.denied=true;tester.clickLink("history:changesTab");
        assertFalse(tester.getLastResponseAsString().contains("ADMIN_ONLY_CATALOG_VALUE"));
        tester.startPage(tester.getLastRenderedPage());
        assertFalse(tester.getLastResponseAsString().contains("ADMIN_ONLY_CATALOG_VALUE"));
        tester.assertInvisible("history:diffPanel");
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
        private boolean allowDiff = true;
        private boolean allowFile = true;
        private String pathDescription;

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

        @Override public boolean canReadFile(String path) { return allowFile; }
        @Override public boolean canReadDiff() { return allowDiff; }
        @Override public List<String> customIgnoreRules() { return List.of("custom"); }
        @Override public List<String> managedIgnoreRules() { return List.of("managed"); }
        @Override public String describePath(String path) { return pathDescription == null ? path : pathDescription; }
    }
}
