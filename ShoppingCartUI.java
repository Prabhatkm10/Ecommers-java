import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableCellEditor;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

// Product Class
class Product {
    private int id;
    private String name;
    private double price;
    private String category;
    private int stock;

    public Product(int id, String name, double price, String category, int stock) {
        this.id = id; 
        this.name = name; 
        this.price = price;
        this.category = category;
        this.stock = stock;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public double getPrice() { return price; }
    public String getCategory() { return category; }
    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    @Override
    public String toString() {
        return name + " ($" + String.format("%.2f", price) + ") - Stock: " + stock;
    }
}

// CartItem Class
class CartItem {
    private Product product;
    private int quantity;

    public CartItem(Product product, int quantity) {
        this.product = product; 
        this.quantity = quantity;
    }

    public Product getProduct() { return product; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public double getTotalPrice() { return product.getPrice() * quantity; }
}

// ShoppingCart Class
class ShoppingCart {
    private List<CartItem> items = new ArrayList<>();

    public boolean addProduct(Product product, int quantity) {
        if (product.getStock() < quantity) {
            return false; // Not enough stock
        }
        
        for (CartItem item : items) {
            if (item.getProduct().getId() == product.getId()) {
                int newQuantity = item.getQuantity() + quantity;
                if (product.getStock() < newQuantity) {
                    return false;
                }
                item.setQuantity(newQuantity);
                product.setStock(product.getStock() - quantity);
                return true;
            }
        }
        items.add(new CartItem(product, quantity));
        product.setStock(product.getStock() - quantity);
        return true;
    }

    public void removeProduct(int productId) {
        CartItem toRemove = null;
        for (CartItem item : items) {
            if (item.getProduct().getId() == productId) {
                // Restore stock
                item.getProduct().setStock(item.getProduct().getStock() + item.getQuantity());
                toRemove = item;
                break;
            }
        }
        if (toRemove != null) {
            items.remove(toRemove);
        }
    }

    public boolean updateQuantity(int productId, int newQuantity) {
        for (CartItem item : items) {
            if (item.getProduct().getId() == productId) {
                int currentQuantity = item.getQuantity();
                int difference = newQuantity - currentQuantity;
                
                if (difference > 0 && item.getProduct().getStock() < difference) {
                    return false; // Not enough stock for increase
                }
                
                item.setQuantity(newQuantity);
                item.getProduct().setStock(item.getProduct().getStock() - difference);
                return true;
            }
        }
        return false;
    }

    public List<CartItem> getItems() { return items; }

    public double getTotalPrice() {
        return items.stream().mapToDouble(CartItem::getTotalPrice).sum();
    }

    public void clearCart() {
        // Restore all stock
        for (CartItem item : items) {
            item.getProduct().setStock(item.getProduct().getStock() + item.getQuantity());
        }
        items.clear();
    }

    public boolean isEmpty() { return items.isEmpty(); }
}

// Custom table cell editor for quantity
class QuantityEditor extends AbstractCellEditor implements TableCellEditor {
    private JSpinner spinner;
    private ShoppingCart cart;
    private Runnable refreshCallback;

    public QuantityEditor(ShoppingCart cart, Runnable refreshCallback) {
        this.cart = cart;
        this.refreshCallback = refreshCallback;
        spinner = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));
    }

    @Override
    public Component getTableCellEditorComponent(JTable table, Object value, boolean isSelected, int row, int column) {
        spinner.setValue(value);
        return spinner;
    }

    @Override
    public Object getCellEditorValue() {
        return spinner.getValue();
    }

    @Override
    public boolean stopCellEditing() {
        int newQuantity = (Integer) spinner.getValue();
        int row = ((JTable) spinner.getParent()).getSelectedRow();
        if (row >= 0) {
            DefaultTableModel model = (DefaultTableModel) ((JTable) spinner.getParent()).getModel();
            String productName = (String) model.getValueAt(row, 0);
            
            for (CartItem item : cart.getItems()) {
                if (item.getProduct().getName().equals(productName)) {
                    if (!cart.updateQuantity(item.getProduct().getId(), newQuantity)) {
                        JOptionPane.showMessageDialog(null, "Not enough stock available!");
                        return false;
                    }
                    refreshCallback.run();
                    break;
                }
            }
        }
        return super.stopCellEditing();
    }
}

// UI Main Class
public class ShoppingCartUI extends JFrame {
    private List<Product> catalog;
    private ShoppingCart cart = new ShoppingCart();
    private JTable cartTable;
    private JLabel totalPriceLabel;
    private JLabel itemCountLabel;
    private DefaultTableModel tableModel;
    private JComboBox<Product> productComboBox;
    private JSpinner quantitySpinner;
    private JComboBox<String> categoryFilter;

    public ShoppingCartUI() {
        setTitle("Enhanced Shopping Cart System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 600);
        setLocationRelativeTo(null);

        // Enhanced product catalog with categories and stock
        catalog = new ArrayList<>(Arrays.asList(
            new Product(1, "MacBook Pro", 1999.99, "Electronics", 5),
            new Product(2, "iPhone 14", 999.99, "Electronics", 10),
            new Product(3, "AirPods Pro", 249.99, "Electronics", 15),
            new Product(4, "Magic Keyboard", 199.99, "Electronics", 8),
            new Product(5, "Coffee Maker", 89.99, "Appliances", 12),
            new Product(6, "Blender", 59.99, "Appliances", 7),
            new Product(7, "Java Programming Book", 45.99, "Books", 20),
            new Product(8, "Wireless Mouse", 29.99, "Electronics", 25),
            new Product(9, "Desk Chair", 299.99, "Furniture", 6),
            new Product(10, "Monitor Stand", 79.99, "Furniture", 10)
        ));

        initUI();
        setLookAndFeel();
    }

    private void setLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getLookAndFeel());
            SwingUtilities.updateComponentTreeUI(this);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void initUI() {
        Container pane = getContentPane();
        pane.setLayout(new BorderLayout());

        // NORTH panel – Product Selection with Category Filter
        JPanel topPanel = new JPanel(new GridBagLayout());
        topPanel.setBorder(BorderFactory.createTitledBorder("Add Products to Cart"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);

        // Category filter
        Set<String> categories = new HashSet<>();
        categories.add("All Categories");
        for (Product p : catalog) {
            categories.add(p.getCategory());
        }
        categoryFilter = new JComboBox<>(categories.toArray(new String[0]));
        categoryFilter.addActionListener(e -> filterProducts());

        productComboBox = new JComboBox<>();
        productComboBox.setPreferredSize(new Dimension(300, 25));
        quantitySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));
        JButton addButton = new JButton("Add to Cart");
        addButton.setBackground(new Color(0, 123, 255));
        addButton.setForeground(Color.WHITE);

        filterProducts(); // Initialize product list

        addButton.addActionListener(e -> {
            Product selectedProduct = (Product) productComboBox.getSelectedItem();
            int qty = (int) quantitySpinner.getValue();
            if (selectedProduct != null && qty > 0) {
                if (cart.addProduct(selectedProduct, qty)) {
                    refreshCartTable();
                    filterProducts(); // Refresh to show updated stock
                } else {
                    JOptionPane.showMessageDialog(this, 
                        "Not enough stock available! Only " + selectedProduct.getStock() + " items in stock.",
                        "Insufficient Stock", JOptionPane.WARNING_MESSAGE);
                }
            }
        });

        gbc.gridx = 0; gbc.gridy = 0;
        topPanel.add(new JLabel("Category:"), gbc);
        gbc.gridx = 1;
        topPanel.add(categoryFilter, gbc);
        gbc.gridx = 2;
        topPanel.add(new JLabel("Product:"), gbc);
        gbc.gridx = 3;
        topPanel.add(productComboBox, gbc);
        gbc.gridx = 4;
        topPanel.add(new JLabel("Quantity:"), gbc);
        gbc.gridx = 5;
        topPanel.add(quantitySpinner, gbc);
        gbc.gridx = 6;
        topPanel.add(addButton, gbc);

        pane.add(topPanel, BorderLayout.NORTH);

        // CENTER panel – Cart Items Table
        String[] columnNames = { "Product", "Quantity", "Unit Price", "Total Price", "Category" };
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 1; // Only quantity column is editable
            }
        };
        
        cartTable = new JTable(tableModel);
        cartTable.getColumnModel().getColumn(1).setCellEditor(new QuantityEditor(cart, this::refreshCartTable));
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        cartTable.getTableHeader().setReorderingAllowed(false);
        
        // Set column widths
        cartTable.getColumnModel().getColumn(0).setPreferredWidth(200);
        cartTable.getColumnModel().getColumn(1).setPreferredWidth(80);
        cartTable.getColumnModel().getColumn(2).setPreferredWidth(100);
        cartTable.getColumnModel().getColumn(3).setPreferredWidth(100);
        cartTable.getColumnModel().getColumn(4).setPreferredWidth(120);

        JScrollPane scrollPane = new JScrollPane(cartTable);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Shopping Cart"));
        pane.add(scrollPane, BorderLayout.CENTER);

        // SOUTH panel – Actions and Summary
        JPanel bottomPanel = new JPanel(new BorderLayout());
        
        // Summary panel
        JPanel summaryPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        itemCountLabel = new JLabel("Items: 0");
        totalPriceLabel = new JLabel("Total: $0.00");
        itemCountLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        totalPriceLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        totalPriceLabel.setForeground(new Color(0, 128, 0));
        
        summaryPanel.add(itemCountLabel);
        summaryPanel.add(Box.createHorizontalStrut(20));
        summaryPanel.add(totalPriceLabel);

        // Action buttons panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton removeButton = new JButton("Remove Selected");
        JButton clearCartButton = new JButton("Clear Cart");
        JButton checkoutButton = new JButton("Checkout");
        
        removeButton.setBackground(new Color(220, 53, 69));
        removeButton.setForeground(Color.WHITE);
        clearCartButton.setBackground(new Color(108, 117, 125));
        clearCartButton.setForeground(Color.WHITE);
        checkoutButton.setBackground(new Color(40, 167, 69));
        checkoutButton.setForeground(Color.WHITE);

        removeButton.addActionListener(e -> {
            int selectedRow = cartTable.getSelectedRow();
            if (selectedRow >= 0) {
                String productName = (String) tableModel.getValueAt(selectedRow, 0);
                for (CartItem item : cart.getItems()) {
                    if (item.getProduct().getName().equals(productName)) {
                        cart.removeProduct(item.getProduct().getId());
                        break;
                    }
                }
                refreshCartTable();
                filterProducts(); // Refresh to show updated stock
            } else {
                JOptionPane.showMessageDialog(this, "Please select an item to remove.", "No Selection", JOptionPane.INFORMATION_MESSAGE);
            }
        });

        clearCartButton.addActionListener(e -> {
            if (!cart.isEmpty()) {
                int result = JOptionPane.showConfirmDialog(this, 
                    "Are you sure you want to clear the entire cart?", 
                    "Clear Cart", JOptionPane.YES_NO_OPTION);
                if (result == JOptionPane.YES_OPTION) {
                    cart.clearCart();
                    refreshCartTable();
                    filterProducts(); // Refresh to show updated stock
                }
            }
        });

        checkoutButton.addActionListener(e -> {
            if (cart.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Cart is empty!");
                return;
            }
            
            StringBuilder summary = new StringBuilder("<html><h2>Order Summary</h2><table border='1'>");
            summary.append("<tr><th>Product</th><th>Qty</th><th>Unit Price</th><th>Total</th></tr>");
            
            for (CartItem item : cart.getItems()) {
                summary.append(String.format("<tr><td>%s</td><td>%d</td><td>$%.2f</td><td>$%.2f</td></tr>",
                        item.getProduct().getName(),
                        item.getQuantity(),
                        item.getProduct().getPrice(),
                        item.getTotalPrice()));
            }
            summary.append("</table>");
            summary.append(String.format("<h3>Total: $%.2f</h3></html>", cart.getTotalPrice()));
            
            JOptionPane.showMessageDialog(this, summary.toString(), "Checkout Complete", JOptionPane.INFORMATION_MESSAGE);
            cart.clearCart();
            refreshCartTable();
            filterProducts(); // Refresh to show updated stock
        });

        buttonPanel.add(removeButton);
        buttonPanel.add(clearCartButton);
        buttonPanel.add(checkoutButton);

        bottomPanel.add(summaryPanel, BorderLayout.WEST);
        bottomPanel.add(buttonPanel, BorderLayout.EAST);
        pane.add(bottomPanel, BorderLayout.SOUTH);
    }

    private void filterProducts() {
        String selectedCategory = (String) categoryFilter.getSelectedItem();
        productComboBox.removeAllItems();
        
        for (Product product : catalog) {
            if ("All Categories".equals(selectedCategory) || product.getCategory().equals(selectedCategory)) {
                productComboBox.addItem(product);
            }
        }
    }

    private void refreshCartTable() {
        tableModel.setRowCount(0); // Clear table
        int totalItems = 0;
        
        for (CartItem item : cart.getItems()) {
            Object[] row = {
                item.getProduct().getName(),
                item.getQuantity(),
                String.format("$%.2f", item.getProduct().getPrice()),
                String.format("$%.2f", item.getTotalPrice()),
                item.getProduct().getCategory()
            };
            tableModel.addRow(row);
            totalItems += item.getQuantity();
        }
        
        itemCountLabel.setText("Items: " + totalItems);
        totalPriceLabel.setText(String.format("Total: $%.2f", cart.getTotalPrice()));
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new ShoppingCartUI().setVisible(true);
        });
    }
}