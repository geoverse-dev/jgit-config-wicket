package dev.geoverse.jgitconfig.wicket;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public final class RestorePanel extends OperationPanel {
 public RestorePanel(String id,ConfigHost host){super(id,host,List.of("Checkout revision (detached HEAD)","Restore as new commit"),"A = revision, B = restore commit message. Requires clean working tree.");}
 @Override protected ConfigHost.Access access(String action){return switch(action){case "Checkout revision (detached HEAD)" -> ConfigHost.Access.WRITE;
case "Restore as new commit" -> ConfigHost.Access.WRITE; default -> throw new IllegalArgumentException();};}
 @Override protected String execute(GitConfig g,String action,String a,String b) throws Exception {switch(action){case "Checkout revision (detached HEAD)" -> { g.checkout(a); return "Revision activated"; }
case "Restore as new commit" -> { g.restore(a,b,host.identity()); return "Configuration restored"; } default -> throw new IllegalArgumentException();}}
}
