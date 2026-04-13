import database.MongoConnection;
import database.WebSocketSync;
import dev.morphia.Datastore;
import dev.morphia.query.filters.Filters;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.staticfiles.Location;
import io.javalin.rendering.template.JavalinThymeleaf;
import logic.*;
import org.bson.types.ObjectId;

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
               Usuario usuario = new Usuario("admin", "1234", Rol.ADMIN);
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


           config.routes.before("/login",  ctx -> redirigirSiAutenticado(ctx, jwtUtil));
           config.routes.before("/signup", ctx -> redirigirSiAutenticado(ctx, jwtUtil));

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

           config.routes.get("/signup",ctx -> {
               ctx.render("/Template/singup.html");
           });
           config.routes.post("/signup",ctx -> {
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
                   ctx.redirect("/login");
               }

           });

           // para cerrar session

           config.routes.get("/cerrarSession", ctx -> {

               ctx.removeCookie("token");
               ctx.removeCookie("user");

               ctx.redirect("/login");
           });



           // configuracion api para principal

           config.routes.get("/principal", ctx -> {
               String token = ctx.cookie("token");
               if (token == null || !jwtUtil.isTokenValid(token)) {
                   ctx.redirect("/login");
                   return;
               }
               String user = ctx.cookie("user");
               String rol  = jwtUtil.getRol(token);

               List<Formulario> formularios = datastore.find(Formulario.class).iterator().toList();

               ctx.render("/Template/principal.html", Map.of(
                       "user",       user,
                       "rol",        rol,
                       "formularios", formularios
               ));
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


           // configuracion para modificar (modificar el formulario)

           config.routes.get("/modificar", ctx -> {
               List<Formulario> formularios = datastore.find(Formulario.class).iterator().toList();
               ctx.render("/Template/modificar.html", Map.of("formulario", formularios));
           });



           config.routes.ws("/ws/sync", ws -> {
               ws.onConnect(ctx ->
                       System.out.println("[WS] Conectado: " + ctx.sessionId()));

               ws.onMessage(ctx -> WebSocketSync.configure(ws, datastore));

               ws.onClose(ctx ->
                       System.out.println("[WS] Desconectado: " + ctx.sessionId()));

               ws.onError(ctx -> {
                   String msg = ctx.error() != null ? ctx.error().getMessage() : "sin detalle";
                   System.err.println("[WS] Error " + ctx.sessionId() + ": " + msg);
               });

           });

           config.routes.delete("/formulario/{id}", ctx -> {
               String token = ctx.cookie("token");
               if (token == null || !jwtUtil.isTokenValid(token)) {
                   ctx.status(401);
                   return;
               }
               String rol = jwtUtil.getRol(token);
               if (!"ADMIN".equals(rol)) {
                   ctx.status(403);
                   return;
               }

               String id = ctx.pathParam("id");
               datastore.find(Formulario.class)
                       .filter(Filters.eq("_id", new ObjectId(id)))
                       .findAndDelete();

               ctx.status(200);
           });



       }).start(8080);

    }
    private static void redirigirSiAutenticado(Context ctx, JwtUtil jwtUtil) {
        String token = ctx.cookie("token");

        if (token != null && jwtUtil.isTokenValid(token)) {
            ctx.redirect("/principal");
            ctx.skipRemainingHandlers();
        }
    }
}


