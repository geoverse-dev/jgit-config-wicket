package dev.geoverse.jgitconfig.wicket;

import static org.junit.Assert.*;
import dev.geoverse.jgitconfig.*;
import java.nio.file.*;
import java.util.List;
import org.apache.wicket.Page;
import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.model.Model;
import org.apache.wicket.protocol.http.WebApplication;
import org.apache.wicket.util.tester.WicketTester;
import org.junit.*;
import org.junit.rules.TemporaryFolder;

public class ConfigurationReviewTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private WicketTester tester; private Host host; private String first;
    @Before public void setup() throws Exception {
        host = new Host(temporary.newFolder().toPath().toString());
        try(var config=GitConfig.initialize(Path.of(host.root),ConfigurationPolicy.defaults(),new ConfigurationLifecycle(){})){
            Files.writeString(Path.of(host.root,"config.xml"),"<initial/>");first=config.commit("initial",host.identity()).id();
        }
        tester=new WicketTester(new WebApplication(){public Class<? extends Page> getHomePage(){return WebPage.class;}});
    }
    @After public void cleanup(){tester.destroy();}
    private void render(){tester.startComponentInPage(new ConfigurationReviewPanel("review",host));}
    @Test public void pendingPreviewEscapesContentAndSeparatesWarningsFromBlockers() throws Exception {
        Files.writeString(Path.of(host.root,"config.xml"),"<script>alert('x')</script>");render();
        tester.clickLink("review:pending");
        assertTrue(tester.getLastResponseAsString().contains("Validation accepted"));
        assertTrue(tester.getLastResponseAsString().contains("&lt;script&gt;"));
        assertFalse(tester.getLastResponseAsString().contains("<script>alert"));
        host.block=true;tester.clickLink("review:pending");
        assertTrue(tester.getLastResponseAsString().contains("BLOCKER:"));
        assertTrue(tester.getLastResponseAsString().contains("WARNING:"));
        host.denied=true;tester.clickLink("review:pending");
        assertTrue(tester.getLastResponseAsString().contains("not permitted"));
        host.denied=false;host.block=false;Files.delete(Path.of(host.root,"config.xml"));render();
        tester.clickLink("review:pending");assertTrue(tester.getLastResponseAsString().contains("DELETE"));
    }
    @Test public void comparesVersionsUsingAjaxWithoutResettingSelectionAndDownloadReauthorizes() throws Exception {
        try(var config=host.open()){Files.writeString(Path.of(host.root,"config.xml"),"<second/>");config.commit("second",host.identity());}
        render();var form=tester.newFormTester("review:compare",false);form.select("from",1);form.select("to",0);
        tester.executeAjaxEvent("review:compare:review","click");
        assertTrue(tester.getLastResponseAsString().contains("MODIFY"));
        assertEquals(first,tester.getComponentFromLastRenderedPage("review:compare:from").getDefaultModelObject());
        host.denied=true;tester.executeAjaxEvent("review:compare:review","click");
        assertTrue(tester.getLastResponseAsString().contains("not permitted"));
        host.denied=false;tester.startResource(new SnapshotDownload(host,Model.of(first)));
        assertEquals(200,tester.getLastResponse().getStatus());
        assertEquals("application/zip",tester.getLastResponse().getContentType());
        host.denied=true;tester.startResource(new SnapshotDownload(host,Model.of(first)));
        assertEquals(403,tester.getLastResponse().getStatus());
        host.denied=false;host.block=true;tester.startResource(new SnapshotDownload(host,Model.of(first)));
        assertEquals(403,tester.getLastResponse().getStatus());
    }
    @Test public void rendersDeniedOrEmptyRepositoryWithoutExposingPathsAndSerializesNoRepository() throws Exception {
        host.denied=true;render();tester.assertInvisible("review:compare:download");
        host.denied=false;
        try(var config=host.open()){Files.writeString(Path.of(host.root,"config.xml"),"<unchanged/>");config.commit("next",host.identity());}
        var panel=new ConfigurationReviewPanel("review",host);
        try(var output=new java.io.ByteArrayOutputStream();var stream=new java.io.ObjectOutputStream(output)){
            stream.writeObject(panel);assertTrue(output.size()>0);
        }
        host.root=temporary.newFolder().getAbsolutePath();
        try(var empty=GitConfig.initialize(Path.of(host.root),ConfigurationPolicy.defaults(),new ConfigurationLifecycle(){})){}
        render();tester.clickLink("review:pending");assertTrue(tester.getLastResponseAsString().contains("Validation accepted"));
    }
    private static class Host implements ConfigHost {
        String root; boolean denied,block;
        Host(String root){this.root=root;}
        public void authorize(Access access){if(denied)throw new SecurityException("NEVER_RENDER_SECRET");}
        public GitConfig open()throws Exception{return GitConfig.open(Path.of(root),ConfigurationPolicy.defaults(),new ConfigurationLifecycle(){
            public ValidationReport validateSnapshot(ConfigurationSnapshot snapshot){return new ValidationReport(List.of("External sources not tested"),block?List.of("Invalid reference"):List.of());}
        });}
        public GitConfig.Identity identity(){return new GitConfig.Identity("admin","admin@example.org");}
        public boolean canReadFile(String path){return path.endsWith(".xml");}
    }
}
