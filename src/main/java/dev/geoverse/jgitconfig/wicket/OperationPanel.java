package dev.geoverse.jgitconfig.wicket;
import org.apache.wicket.markup.html.panel.Panel;
import org.apache.wicket.markup.html.form.*;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.model.Model;
import dev.geoverse.jgitconfig.GitConfig;
import java.util.List;
public abstract class OperationPanel extends Panel {
 protected final ConfigHost host;
 protected OperationPanel(String id, ConfigHost host, List<String> actions, String help) {
  super(id); this.host=host;
  var action=Model.of(actions.get(0)); var a=Model.of(""); var b=Model.of(""); var confirm=Model.of(false); var result=Model.of("");
  add(new Label("help",help)); add(new Label("result",result));
  Form<Void> form=new Form<Void>("form") { @Override protected void onSubmit(){
   try { var access=access(action.getObject()); host.authorize(access);
    if(access!=ConfigHost.Access.READ && !Boolean.TRUE.equals(confirm.getObject())) {result.setObject("Confirmation required"); return;}
    try(GitConfig g=host.open()){String output=execute(g,action.getObject(),a.getObject()==null?"":a.getObject(),b.getObject()==null?"":b.getObject()); result.setObject(output.length()>100000?output.substring(0,100000)+"\n[truncated]":output);}
    if(host.activationPending())setResponsePage(getPage().getClass());
   } catch(Exception e){result.setObject("Operation failed or denied. Consult the host administrator.");} finally {confirm.setObject(false);}
  }};
  form.add(new DropDownChoice<String>("action",action,actions).setRequired(true)); form.add(new TextArea<String>("a",a)); form.add(new TextField<String>("b",b)); form.add(new CheckBox("confirm",confirm)); add(form);
 }
 protected static String ref(String s){return s.isBlank()?"HEAD":s;}
 @Override protected void onConfigure(){
  super.onConfigure();
  try{host.authorize(ConfigHost.Access.READ);get("form").setVisible(true);}
  catch(Exception denied){get("form").setVisible(false);get("result").setDefaultModelObject("Operation failed or denied. Consult the host administrator.");}
 }
 protected abstract ConfigHost.Access access(String action);
 protected abstract String execute(GitConfig g,String action,String a,String b) throws Exception;
}
