package logic;

import dev.morphia.annotations.Entity;

@Entity("Foto")
public class Foto {

    private String name;
    private String fotoBas64;

    public Foto(String name, String fotoBas64) {
        this.name = name;
        this.fotoBas64 = fotoBas64;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFotoBas64() {
        return fotoBas64;
    }

    public void setFotoBas64(String fotoBas64) {
        this.fotoBas64 = fotoBas64;
    }
}
