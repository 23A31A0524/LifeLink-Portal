package com.lifelink;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
@RestController
@RequestMapping("/api")
public class Api {
 private final JdbcTemplate db; private final String admin;
 public Api(JdbcTemplate db,@Value("${app.admin}") String admin){this.db=db;this.admin=admin;}
 static final Set<String> GROUPS=Set.of("A+","A-","B+","B-","AB+","AB-","O+","O-");
 String str(Map<String,Object> m,String k,int max){Object o=m.get(k);String s=o==null?"":o.toString().trim();if(s.isEmpty()||s.length()>max)throw bad("Invalid "+k);return s;}
 int num(Map<String,Object> m,String k,int min,int max){try{int n=Integer.parseInt(str(m,k,10));if(n<min||n>max)throw bad("Invalid "+k);return n;}catch(NumberFormatException e){throw bad("Invalid "+k);}}
 String group(Map<String,Object> m){String g=str(m,"bloodGroup",5);if(!GROUPS.contains(g))throw bad("Invalid blood group");return g;}
 String phone(Map<String,Object> m){String p=str(m,"phone",30);if(!p.matches("[+0-9 ()-]{7,30}"))throw bad("Invalid phone");return p;}
 ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
 String hash(String s){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 void auth(String key){if(admin.isBlank()||key==null||!MessageDigest.isEqual(hash(admin).getBytes(StandardCharsets.UTF_8),hash(key).getBytes(StandardCharsets.UTF_8)))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Admin access required");}
 @PostMapping("/donors") public Map<String,Object> donor(@RequestBody Map<String,Object> m){String token=UUID.randomUUID().toString()+UUID.randomUUID();db.update("INSERT INTO donors(name,age,blood_group,city,phone,token_hash) VALUES(?,?,?,?,?,?)",str(m,"name",120),num(m,"age",18,65),group(m),str(m,"city",120),phone(m),hash(token));return Map.of("token",token);}
 @PostMapping("/requests") public Map<String,Object> request(@RequestBody Map<String,Object> m){db.update("INSERT INTO requests(patient,blood_group,hospital,city,phone,units) VALUES(?,?,?,?,?,?)",str(m,"patient",120),group(m),str(m,"hospital",160),str(m,"city",120),phone(m),num(m,"units",1,20));return Map.of("ok",true);}
 @GetMapping("/profile") public Map<String,Object> profile(@RequestHeader(value="X-Member-Token",defaultValue="") String token){var rows=db.queryForList("SELECT id,name,age,blood_group,city,verified,donation_date FROM donors WHERE token_hash=?",hash(token));if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid member token");return rows.get(0);}
 @GetMapping("/admin") public Map<String,Object> dashboard(@RequestHeader(value="X-Admin-Key",defaultValue="") String key){auth(key);return Map.of("donors",db.queryForList("SELECT id,name,age,blood_group,city,phone,verified,donation_date FROM donors ORDER BY id DESC"),"requests",db.queryForList("SELECT * FROM requests ORDER BY id DESC"));}
 @PostMapping("/admin/donors/{id}/verify") public Map<String,Object> verify(@PathVariable long id,@RequestHeader(value="X-Admin-Key",defaultValue="") String key,@RequestBody Map<String,Object> m){auth(key);String date=str(m,"date",10);try{if(LocalDate.parse(date).isAfter(LocalDate.now()))throw bad("Future date");}catch(java.time.format.DateTimeParseException e){throw bad("Invalid date");}if(db.update("UPDATE donors SET verified=TRUE,donation_date=? WHERE id=?",date,id)==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND);return Map.of("ok",true);}
 @PostMapping("/admin/requests/{id}") public Map<String,Object> status(@PathVariable long id,@RequestHeader(value="X-Admin-Key",defaultValue="") String key,@RequestBody Map<String,Object> m){auth(key);String s=str(m,"status",20);if(!Set.of("Pending","Approved","Closed").contains(s))throw bad("Invalid status");if(db.update("UPDATE requests SET status=? WHERE id=?",s,id)==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND);return Map.of("ok",true);}
}
