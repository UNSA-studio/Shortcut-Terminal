package unsa.st.com.system;

import java.util.*;

/** Small, deterministic shell-like languages. Never invokes a host process or host filesystem. */
public final class ScriptSandbox {
    public static final String DENIED = "You/Shouldn't/Do/This";
    public static final int MAX_FILES = 64, MAX_FILE = 4096, MAX_TOTAL = 16384;
    private static final Set<String> DIALECTS = Set.of("sh", "ps1", "cmd");
    private ScriptSandbox() {}
    public static boolean dialect(String name) { return DIALECTS.contains(name.toLowerCase(Locale.ROOT)); }
    public static String wrap(String path, String content) {
        String lower=path.toLowerCase(Locale.ROOT);
        for (String name : DIALECTS) if (lower.endsWith("."+name)) return name+"\n"+content;
        return content;
    }
    static List<String> compile(String source) {
        int end=source.indexOf('\n');
        int semi=source.indexOf(';'); if (semi>=0 && (end<0 || semi<end)) end=semi;
        String lang=(end<0 ? source : source.substring(0,end)).strip();
        if (!dialect(lang)) return null;
        List<String> result=new ArrayList<>(); result.add("once 1");
        String body=end<0 ? "" : source.substring(end+1);
        StringBuilder line=new StringBuilder(); char quote=0;
        for (int i=0;i<=body.length();i++) {
            char c=i==body.length() ? '\n' : body.charAt(i);
            if (quote!=0) { line.append(c); if (c==quote) quote=0; }
            else if (c=='\"' || c=='\'') { quote=c; line.append(c); }
            else if (c==';' || c=='\n' || c=='\r') {
                String command=line.toString().strip(); line.setLength(0);
                if (command.isEmpty() || command.startsWith("#") || command.startsWith("::") || command.equalsIgnoreCase("@echo off") || command.toLowerCase(Locale.ROOT).startsWith("rem ")) continue;
                String[] parts=command.split("\\s+",2);
                if (parts[0].equals("every") && result.size()==1 && parts.length==2) result.set(0,command);
                else if (parts[0].equals("wait") && parts.length==2) result.add(command);
                else result.add("sandbox "+command);
            } else line.append(c);
        }
        if (quote!=0) throw new IllegalArgumentException("quote");
        if (result.size()==1) throw new IllegalArgumentException("empty script");
        return result;
    }
    public static final class State {
        private final UUID id;
        private String cwd="/";
        private final Map<String,String> files=new TreeMap<>();
        public State() { this(UUID.randomUUID()); }
        State(UUID id) { this.id=Objects.requireNonNull(id); }
        public UUID id() { return id; }
        String cwd() { return cwd; }
        Map<String,String> files() { return Collections.unmodifiableMap(files); }
        boolean restoreFile(String path,String content) {
            if (!path.startsWith("/") || !Objects.equals(path,path(path)) || !write(path,content)) return false;
            return true;
        }
        void restoreCwd(String value) { String p=path(value); cwd=p==null ? "/" : p; }
        private String path(String input) {
            if (input.isEmpty() || input.length()>128 || input.indexOf('\0')>=0 || input.indexOf('\\')>=0 || input.indexOf(':')>=0) return null;
            String raw=input.startsWith("/") ? input : cwd+"/"+input;
            var parts=new ArrayDeque<String>();
            for (String part:raw.split("/")) {
                if (part.isEmpty() || part.equals(".")) continue;
                if (part.equals("..")) { if (parts.isEmpty()) return null; parts.removeLast(); }
                else { if (part.length()>64) return null; parts.addLast(part); }
            }
            String p="/"+String.join("/",parts);
            for (String restricted:List.of("/proc","/sys","/dev","/etc","/root","/host","/sdcard","/storage","/data"))
                if (p.equals(restricted) || p.startsWith(restricted+"/")) return null;
            return p;
        }
        private boolean write(String path,String content) {
            if (path.equals("/") || content.length()>MAX_FILE || !files.containsKey(path) && files.size()>=MAX_FILES) return false;
            long size=content.length();
            for (var e:files.entrySet()) if (!e.getKey().equals(path)) size+=e.getValue().length();
            if (size>MAX_TOTAL) return false;
            files.put(path,content); return true;
        }
    }
    private static List<String> tokens(String command) {
        var out=new ArrayList<String>(); var token=new StringBuilder(); char quote=0; boolean active=false;
        for (int i=0;i<command.length();i++) {
            char c=command.charAt(i);
            if (quote!=0) { if (c==quote) quote=0; else token.append(c); active=true; }
            else if (c=='\"' || c=='\'') { quote=c; active=true; }
            else if (c=='|' || c=='&' || c=='<' || c=='`' || c=='$' || c=='%' || c=='\\') return null;
            else if (c=='>') {
                if (active) { out.add(token.toString()); token.setLength(0); active=false; }
                if (i+1<command.length() && command.charAt(i+1)=='>') { out.add(">>"); i++; } else out.add(">");
            } else if (Character.isWhitespace(c)) { if (active) { out.add(token.toString()); token.setLength(0); active=false; } }
            else { token.append(c); active=true; }
        }
        if (quote!=0) return null;
        if (active) out.add(token.toString());
        return out;
    }
    public static String execute(State state,String command) {
        var t=tokens(command);
        if (t==null || t.isEmpty()) return DENIED;
        String op=t.getFirst().toLowerCase(Locale.ROOT);
        switch (op) {
            case "pwd", "get-location" -> { return t.size()==1 ? state.cwd : DENIED; }
            case "echo", "write-output" -> {
                int redirect=-1;
                for (int i=1;i<t.size();i++) if (t.get(i).equals(">") || t.get(i).equals(">>")) { if (redirect!=-1) return DENIED; redirect=i; }
                if (redirect<0) return String.join(" ",t.subList(1,t.size()));
                if (redirect+2!=t.size()) return DENIED;
                String p=state.path(t.get(redirect+1)); if (p==null) return DENIED;
                String text=String.join(" ",t.subList(1,redirect))+"\n";
                if (t.get(redirect).equals(">>")) text=state.files.getOrDefault(p,"")+text;
                return state.write(p,text) ? "" : "SSD quota exceeded";
            }
            case "cat", "type", "get-content" -> {
                if (t.size()!=2) return DENIED; String p=state.path(t.get(1));
                return p==null ? DENIED : state.files.getOrDefault(p,"No such virtual file");
            }
            case "set-content", "add-content" -> {
                if (t.size()!=3) return DENIED; String p=state.path(t.get(1)); if (p==null) return DENIED;
                String value=t.get(2)+"\n"; if (op.equals("add-content")) value=state.files.getOrDefault(p,"")+value;
                return state.write(p,value) ? "" : "SSD quota exceeded";
            }
            case "cd", "set-location" -> {
                if (t.size()!=2) return DENIED; String p=state.path(t.get(1));
                if (p==null) return DENIED; state.cwd=p; return p;
            }
            case "ls", "dir", "get-childitem" -> {
                if (t.size()>2) return DENIED; String p=state.path(t.size()==2 ? t.get(1) : state.cwd);
                if (p==null) return DENIED; String prefix=p.equals("/") ? p : p+"/";
                var names=new TreeSet<String>();
                for (String name:state.files.keySet()) if (name.startsWith(prefix)) names.add(name.substring(prefix.length()).split("/",2)[0]);
                return String.join("\n",names);
            }
            case "rm", "del", "remove-item" -> {
                if (t.size()!=2) return DENIED; String p=state.path(t.get(1)); if (p==null) return DENIED;
                return state.files.remove(p)==null ? "No such virtual file" : "";
            }
            default -> { return DENIED; }
        }
    }
}
