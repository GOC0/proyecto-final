import database.MongoConnection;
import dev.morphia.Datastore;
import dev.morphia.query.filters.Filters;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import io.javalin.rendering.template.JavalinThymeleaf;
import logic.JwtUtil;
import logic.Usuario;

import java.util.Map;

public class Main {

   static void main (String[] args) {


       Datastore datastore = MongoConnection.getInstance().getDatastore();
       JwtUtil jwtUtil = new JwtUtil("clave-super-secreta-de-32-caracteres!!");


       try{
       Usuario encontrado =  datastore.find(Usuario.class)
               .filter(
                       Filters.eq("usuario", "admin"),
                       Filters.eq("contrasena", "1234")
               )
               .first();

           if (encontrado == null) {
               Usuario usuario = new Usuario("admin", "1234");
               datastore.save(usuario);
               System.out.println("Usuario guardado en MongoDB");
           } else {
               System.out.println("Usuario ya existe: " + encontrado.getUsuario());
           }
       }catch (Exception e){
           System.out.println(e.getMessage());
       }

       var app =Javalin.create(config->{
           config.fileRenderer(new JavalinThymeleaf());

           config.staticFiles.add(staticFileConfig -> {
               staticFileConfig.hostedPath="/";
               staticFileConfig.directory="/design";
               staticFileConfig.location = Location.CLASSPATH;

           });

           config.routes.get("/",ctx->ctx.redirect("/login"));

           config.routes.get("/login",ctx -> {
               ctx.render("/Template/login.html");
           });

           config.routes.post("/login",ctx -> {
               String username = ctx.formParam("username");
               String password = ctx.formParam("password");

               Usuario en =  datastore.find(Usuario.class)
                       .filter(
                               Filters.eq("usuario", username)
                       )
                       .first();


               if (en != null && en.getContrasena().equals(password)) {
                   String token = jwtUtil.generateToken(
                           en.getUsuario(),
                           en.getRol().name()
                   );
                   ctx.json(Map.of("token", token));
               } else {
                   ctx.redirect("/login");
               }
           });

           config.routes.get("/singup",ctx -> {
               ctx.render("/Template/singup.html");
           });
           config.routes.post("/singup",ctx -> {
               String username = ctx.formParam("username");
               String password = ctx.formParam("password");

               Usuario en =  datastore.find(Usuario.class)
                       .filter(
                               Filters.eq("usuario", "admin"),
                               Filters.eq("contrasena", "1234")
                       )
                       .first();

               if (en == null) {
                   datastore.save(new Usuario(username, password));
               }else{
                   System.out.println("Usuario ya registrado en MongoDB");
                   ctx.redirect("/Template/singup.html");
               }

               ctx.sessionAttribute("username", en.getUsuario());

           });



       }).start(8080);

    }
}
