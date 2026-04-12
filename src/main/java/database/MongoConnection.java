package database;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import dev.morphia.Datastore;
import dev.morphia.Morphia;
import dev.morphia.config.MorphiaConfig;
public class MongoConnection {

    private static MongoConnection instance;
    private final Datastore datastore;

    private MongoConnection() {
        String password= "Kx7KWsXGD2gJ4AMT";
        String connectionString =
                "mongodb+srv://cxce0001_db_user:" + password +
                        "@cluster0.1ekpkae.mongodb.net/cxce0001_db?retryWrites=true&w=majority";
        MongoClient mongoClient = MongoClients.create(connectionString);

        MorphiaConfig config = MorphiaConfig.load()
                .database("cxce0001_db")
                .packages(java.util.List.of("logic"))
                .applyIndexes(true);

        this.datastore = Morphia.createDatastore(mongoClient, config);
    }

    public static synchronized MongoConnection getInstance() {
        if (instance == null) {
            instance = new MongoConnection();
        }
        return instance;
    }

    public Datastore getDatastore() {
        return datastore;
    }
}

