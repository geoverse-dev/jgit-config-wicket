package dev.geoverse.jgitconfig.wicket;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public final class RemotesPanel extends OperationPanel {
 public RemotesPanel(String id,ConfigHost host){super(id,host,List.of("List remotes","Add remote","Fetch","Pull fast-forward","Push"),"A = remote name; B = URL for add, branch for pull.");}
 @Override protected ConfigHost.Access access(String action){return switch(action){case "List remotes" -> ConfigHost.Access.READ;
case "Add remote" -> ConfigHost.Access.REMOTE;
case "Fetch" -> ConfigHost.Access.REMOTE;
case "Pull fast-forward" -> ConfigHost.Access.REMOTE;
case "Push" -> ConfigHost.Access.REMOTE; default -> throw new IllegalArgumentException();};}
 @Override protected String execute(GitConfig g,String action,String a,String b) throws Exception {switch(action){case "List remotes" -> { return g.remotes().toString(); }
case "Add remote" -> { g.addRemote(a,b); return "Remote added"; }
case "Fetch" -> { g.fetch(a,host.credentials(a)); return "Fetched"; }
case "Pull fast-forward" -> { g.pull(a,b,host.credentials(a)); return "Pulled"; }
case "Push" -> { g.push(a,host.credentials(a)); return "Pushed"; } default -> throw new IllegalArgumentException();}}
}
