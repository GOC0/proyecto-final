package logic;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import org.bson.types.ObjectId;

@Entity("Persona")
public class Persona {
    @Id
    private ObjectId id;

    private String nombre;
    private String apellido;
    private String telefono;
    private String direccion;

    public Persona(String nombre, String apellido, String telefono, String direccion, Foto foto) {
        this.nombre = nombre;
        this.apellido = apellido;
        this.telefono = telefono;
        this.direccion = direccion;
    }
}
