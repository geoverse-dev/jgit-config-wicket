package dev.geoverse.jgitconfig.wicket;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public final class BranchesPanel extends OperationPanel {
 public BranchesPanel(String id,ConfigHost host){super(id,host,List.of("List branches","Create branch","Activate branch"),"Create: A = branch, B = starting revision. Activate: A = branch.");}
 @Override protected ConfigHost.Access access(String action){return switch(action){case "List branches" -> ConfigHost.Access.READ;
case "Create branch" -> ConfigHost.Access.WRITE;
case "Activate branch" -> ConfigHost.Access.WRITE; default -> throw new IllegalArgumentException();};}
 @Override protected String execute(GitConfig g,String action,String a,String b) throws Exception {switch(action){case "List branches" -> { return g.branches().toString(); }
case "Create branch" -> { g.createBranch(a,ref(b)); return "Branch created"; }
case "Activate branch" -> { host.activateBranch(g,a); return host.activationPending()?"Activation queued":"Branch activated"; } default -> throw new IllegalArgumentException();}}
}
