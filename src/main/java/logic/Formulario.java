package logic;

import dev.morphia.annotations.Embedded;
import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import org.bson.types.ObjectId;

import java.util.Date;

@Entity("Formulario")
public class Formulario {
    @Id
    private ObjectId id;

    private String nombre;
    private String apellido;
    private String telefono;
    private String latitud ;
    private String longitud;
    private String sector;
    private Foto foto;
    private String nivelEscolar;
    private String Usuario;
    private Date date;

    public Formulario(String nombre, String apellido, String telefono, String latitud,String longitud, Foto foto, String sector, String nivelEscolar, String Usuario, Date date) {
        this.nombre = nombre;
        this.apellido = apellido;
        this.telefono = telefono;
        this.latitud= latitud;
        this.longitud = longitud;
        this.foto = foto;
        this.sector = sector;
        this.nivelEscolar = nivelEscolar;
        this.Usuario = Usuario;
        this.date = date;
    }

    public Formulario() {
    }
    public ObjectId getId() {return id;}

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getApellido() {
        return apellido;
    }

    public void setApellido(String apellido) {
        this.apellido = apellido;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getLatitud() {
        return latitud;
    }

    public void setLatitud(String latitud) {
        this.latitud = latitud;
    }

    public String getLongitud() {
        return longitud;
    }

    public void setLongitud(String longitud) {
        this.longitud = longitud;
    }

    public Foto getFoto() {
        return foto;
    }

    public void setFoto(Foto foto) {
        this.foto = foto;
    }

    public String getSector() {
        return sector;
    }

    public void setSector(String sector) {
        this.sector = sector;
    }

    public String getNivelEscolar() {
        return nivelEscolar;
    }

    public void setNivelEscolar(String nivelEscolar) {
        this.nivelEscolar = nivelEscolar;
    }

    public String getUsuario() {
        return Usuario;
    }

    public void setUsuario(String usuario) {
        Usuario = usuario;
    }
}
