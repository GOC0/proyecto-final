import database.MongoConnection;
import dev.morphia.Datastore;
import dev.morphia.query.filters.Filters;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import io.javalin.rendering.template.JavalinThymeleaf;
import logic.Formulario;
import logic.Foto;
import logic.JwtUtil;
import logic.Usuario;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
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
                   ctx.cookie("token", token);
                   ctx.cookie("user", en.getUsuario());
                   ctx.redirect("/principal");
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
                               Filters.eq("usuario", username)
                       )
                       .first();

               if (en == null) {
                   Usuario u = new Usuario(username, password);
                   datastore.save(u);
                   String token = jwtUtil.generateToken(
                           u.getUsuario(),
                           u.getRol().name()
                   );
                   ctx.cookie("token", token);
                   ctx.cookie("user", u.getUsuario());
                   ctx.redirect("/principal");
               }else{
                   System.out.println("Usuario ya registrado en MongoDB");
                   ctx.redirect("/Template/login.html");
               }

           });

           // para cerrar session

           config.routes.get("/cerrarSession", ctx -> {

               ctx.removeCookie("token");
               ctx.removeCookie("user");

               ctx.redirect("/login");
           });



           // configuracion api para principal

           config.routes.get("/principal",ctx -> {
               String token = ctx.cookie("token");

               if (token == null || !jwtUtil.isTokenValid(token)) {
                   ctx.redirect("/login");
               }
               String user = ctx.cookie("user");

               ctx.render("/Template/principal.html",Map.of("user",user));
           });

           config.routes.post("/principal",ctx -> {

           });


           //configuracion para formulario

           config.routes.get("/formulario",ctx -> {
               List<String> sector= new ArrayList<>();
               sector.add("santiago");
               sector.add("Montecristi");
               sector.add(" Puerto Plata");
               sector.add("Dajabón");
               sector.add("Espaillat");
               sector.add("Valverde");



               ctx.render("/Template/formulario.html",Map.of("sector",sector));
           });

           config.routes.post("/formulario", ctx -> {
               String nombre     = ctx.formParam("nombre");
               String apellido   = ctx.formParam("apellido");
               String telefono   = ctx.formParam("telefono");
               String latitud    = ctx.formParam("latitud");
               String longitud   = ctx.formParam("longitud");
               String sector     = ctx.formParam("sector");
               String fotoNombre = ctx.formParam("fotoNombre");
               String fotoBase64 = ctx.formParam("fotoBase64");

               if (nombre == null || apellido == null || telefono == null ||
                       latitud == null || longitud == null || sector == null ||
                       fotoBase64 == null) {
                   ctx.status(400).result("Todos los campos son requeridos");
                   return;
               }

               try {
                   Base64.getDecoder().decode(fotoBase64);
               } catch (IllegalArgumentException e) {
                   ctx.status(400).result("Foto inválida");
                   return;
               }

               Foto foto = new Foto(fotoNombre, fotoBase64);

               Formulario formulario = new Formulario(
                       nombre, apellido, telefono,
                       latitud, longitud, foto,
                       sector
               );

               datastore.save(formulario);

               ctx.redirect("/formulario");
           });

       }).start(8080);

    }
}
