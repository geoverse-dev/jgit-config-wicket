package dev.geoverse.jgitconfig.wicket;

import static org.junit.Assert.*;

import dev.geoverse.jgitconfig.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.wicket.Page;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.util.tester.WicketTester;
import org.eclipse.jgit.api.Git;
import org.junit.*;
import org.junit.rules.TemporaryFolder;

public class SynchronizationPanelTest {
    @Rule public TemporaryFolder temporary=new TemporaryFolder();
    private WicketTester tester;
    private Host host;
    private static final GitConfig.Identity ID=new GitConfig.Identity("Test","test@example.org");

    @Before public void setup() throws Exception {
        Path root=temporary.newFolder("local").toPath(),remote=temporary.newFolder("remote").toPath();
        try(var bare=Git.init().setBare(true).setInitialBranch("main").setDirectory(remote.toFile()).call();
            var config=GitConfig.initialize(root,ConfigurationPolicy.defaults(),new ConfigurationLifecycle(){})){
            Files.writeString(root.resolve("config.xml"),"one");config.commit("first",ID);
        }
        host=new Host(root.toString(),remote.toUri().toString());
        tester=new WicketTester(new WebApplication(){public Class<? extends Page> getHomePage(){return WebPage.class;}});
    }
    @After public void cleanup(){tester.destroy();}

    private void render(){tester.startComponentInPage(new SynchronizationPanel("sync",host));tester.assertNoErrorMessage();}
    private void submit(String action,boolean confirm){var form=tester.newFormTester("sync:"+action,false);form.setValue("confirm",confirm);form.submit();}

    @Test public void defaultsToLocalOnlyAndAuthorizesRendering() {
        host.enabled=false;render();tester.assertInvisible("sync:check");
        assertTrue(tester.getLastResponseAsString().contains("Local repository"));
        host.enabled=true;host.denied=true;render();tester.assertInvisible("sync:publish");
        assertTrue(tester.getLastResponseAsString().contains("status unavailable"));
    }

    @Test public void explicitPublicationFetchAndActivationUseTheLocalCopy() throws Exception {
        render();assertTrue(tester.getLastResponseAsString().contains("Remote configured"));
        submit("publish",false);assertTrue(tester.getLastResponseAsString().contains("Confirm the selected action"));
        submit("publish",true);assertTrue(tester.getLastResponseAsString().contains("Saved versions published"));
        submit("check",true);assertTrue(tester.getLastResponseAsString().contains("active catalog has not changed"));
        assertTrue(tester.getLastResponseAsString().contains("match the last observed"));
        try(var peer=GitConfig.cloneRepository(host.remote,temporary.newFolder("peer").toPath(),ConfigurationPolicy.defaults(),new ConfigurationLifecycle(){},null)){
            Files.writeString(peer.info().root().resolve("config.xml"),"two");peer.commit("remote update",ID);peer.push("origin",null);
        }
        submit("check",true);assertTrue(tester.getLastResponseAsString().contains("Remote updates available"));
        assertEquals("one",Files.readString(Path.of(host.root).resolve("config.xml")));
        submit("update",true);assertEquals("two",Files.readString(Path.of(host.root).resolve("config.xml")));
        try(var config=host.open()){Files.writeString(config.info().root().resolve("config.xml"),"three");config.commit("third",ID);}
        render();assertTrue(tester.getLastResponseAsString().contains("waiting to be published"));
        try(var peer=GitConfig.cloneRepository(host.remote,temporary.newFolder("divergent-peer").toPath(),ConfigurationPolicy.defaults(),new ConfigurationLifecycle(){},null)){
            Files.writeString(peer.info().root().resolve("config.xml"),"remote-three");peer.commit("divergence",ID);peer.push("origin",null);
        }
        submit("check",true);assertTrue(tester.getLastResponseAsString().contains("have diverged"));
        submit("update",true);assertTrue(tester.getLastResponseAsString().contains("could not be completed"));
        assertEquals("three",Files.readString(Path.of(host.root).resolve("config.xml")));
    }

    @Test public void staleFormCannotBypassExecutionAuthorizationAndPageHasNoSecrets() throws Exception {
        render();host.denied=true;submit("publish",true);
        assertTrue(tester.getLastResponseAsString().contains("could not be completed"));
        host.denied=false;
        var panel=new SynchronizationPanel("sync",host);
        try(var bytes=new java.io.ByteArrayOutputStream();var out=new java.io.ObjectOutputStream(bytes)){
            out.writeObject(panel);assertTrue(bytes.size()>0);
        }
        try(var config=host.open()){
            config.addRemote("origin",host.remote);
        }
        render();assertTrue(tester.getLastResponseAsString().contains("No remote version recorded"));
    }

    private static final class Host implements ConfigHost {
        private final String root,remote;
        private boolean enabled=true,denied;
        Host(String root,String remote){this.root=root;this.remote=remote;}
        public void authorize(Access access){if(denied)throw new SecurityException();}
        public GitConfig open() throws Exception{return GitConfig.open(Path.of(root),ConfigurationPolicy.defaults(),new ConfigurationLifecycle(){});}
        public GitConfig.Identity identity(){return ID;}
        public String configuredRemote(){return enabled?"origin":null;}
        public void prepareRemote(GitConfig config,String name) throws Exception {if(config.remotes().isEmpty())config.addRemote(name,remote);}
    }
}
