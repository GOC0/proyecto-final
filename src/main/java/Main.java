import database.MongoConnection;
import dev.morphia.Datastore;
import dev.morphia.query.filters.Filters;
import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;
import io.javalin.rendering.template.JavalinThymeleaf;
import logic.Usuario;

public class Main {

   static void main (String[] args) {
       Datastore datastore = MongoConnection.getInstance().getDatastore();

// 1. Primero buscar si ya existe
       Usuario encontrado = datastore.find(Usuario.class)
               .filter(
                       Filters.eq("usuario", "admin"),
                       Filters.eq("contrasena", "1234")
               )
               .first();

// 2. Si NO existe, guardarlo (registro)
       if (encontrado == null) {
           Usuario usuario = new Usuario("admin", "1234");
           datastore.save(usuario);
           System.out.println("✅ Usuario creado");
       } else {
           // 3. Si YA existe, login exitoso
           System.out.println("✅ Usuario encontrado: " + encontrado.getUsuario());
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




           });



       }).start(8080);

    }
}
