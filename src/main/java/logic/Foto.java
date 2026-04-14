package logic;

import dev.morphia.annotations.Embedded;
import dev.morphia.annotations.Entity;

@Entity
public class Foto {

    private String name;
    private String fotoBase64;

    public Foto() {}

    public Foto(String name, String fotoBase64) {
        this.name = name;
        this.fotoBase64 = fotoBase64;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFotoBase64() {
        return fotoBase64;
    }

    public void setFotoBase64(String fotoBase64) {
        this.fotoBase64 = fotoBase64;
    }
}
