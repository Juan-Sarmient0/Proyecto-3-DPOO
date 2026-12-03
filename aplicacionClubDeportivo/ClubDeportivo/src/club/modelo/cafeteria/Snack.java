package club.modelo.cafeteria;

import java.util.ArrayList;
import java.util.List;

public class Snack extends ProductoCafeteria implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private ArrayList<String> alergenos;

    public Snack(String nombre, double precio, List<String> alergenos) {
        super(nombre, precio);
        this.alergenos = alergenos == null ? new ArrayList<String>() : new ArrayList<String>(alergenos);
    }

    public List<String> getAlergenos() { return alergenos; }

    public void setAlergenos(ArrayList<String> alergenos) 
    { this.alergenos = alergenos; }
}
