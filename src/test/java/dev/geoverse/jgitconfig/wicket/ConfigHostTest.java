package dev.geoverse.jgitconfig.wicket;
import org.junit.Test;
import static org.junit.Assert.*;
import dev.geoverse.jgitconfig.GitConfig;
public class ConfigHostTest {
 @org.junit.Rule public org.junit.rules.TemporaryFolder temporary=new org.junit.rules.TemporaryFolder();
 @Test public void remotePanelsDestroyCredentialsEvenWhenTheOperationFails() throws Exception {
  GitConfig.Credentials[] acquired=new GitConfig.Credentials[1];
  ConfigHost host=new ConfigHost(){
   public void authorize(Access access){}
   public GitConfig open(){throw new UnsupportedOperationException();}
   public GitConfig.Identity identity(){throw new UnsupportedOperationException();}
   public GitConfig.Credentials credentials(String remote){
    acquired[0]=new GitConfig.Credentials("test", "test-only".toCharArray());
    return acquired[0];
   }
  };
  var tester=new org.apache.wicket.util.tester.WicketTester(new org.apache.wicket.protocol.http.WebApplication(){
   public Class<? extends org.apache.wicket.Page> getHomePage(){return org.apache.wicket.markup.html.WebPage.class;}
  });
  try {
   var panel=new RemotesPanel("remotes",host);
   var root=temporary.newFolder("credentials-repo").toPath();
   try(var config=GitConfig.initialize(root,dev.geoverse.jgitconfig.ConfigurationPolicy.defaults(),new dev.geoverse.jgitconfig.ConfigurationLifecycle(){})){
    for(String action:java.util.List.of("Fetch","Pull fast-forward","Push")){
     assertThrows(Exception.class,()->panel.execute(config,action,"missing","main"));
     assertThrows(IllegalStateException.class,()->acquired[0].password());
    }
   }
  } finally { tester.destroy(); }
 }
 @Test public void sensitiveReadsDefaultToDenied() throws Exception {
  ConfigHost h=new ConfigHost(){public void authorize(Access a){throw new SecurityException();} public GitConfig open(){throw new UnsupportedOperationException();} public GitConfig.Identity identity(){throw new UnsupportedOperationException();}};
  assertFalse(h.canReadFile("secret.xml")); assertFalse(h.canReadDiff()); assertNull(h.credentials("origin"));
 }
}
