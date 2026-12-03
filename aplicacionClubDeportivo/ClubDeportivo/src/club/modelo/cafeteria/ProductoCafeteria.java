package club.modelo.cafeteria;


import club.modelo.tienda.Producto;
public abstract class ProductoCafeteria extends Producto implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    public ProductoCafeteria(String nombre, double precio) {
        super(nombre, precio);
    }
}
