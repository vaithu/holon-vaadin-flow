-- Low-stock alert fixtures for the ListingBundle-backed threshold alert component.
INSERT INTO crm_stock_alert
    (sku, item_name, warehouse, warehouse_code, bay, on_hand, reorder_point, scale_maximum,
     days_metric, impact_amount, currency, alert_state, action_label, display_order)
VALUES
    ('PT-SEN-T2', 'Temperature sensor T2-Pro', 'Warehouse A', 'A', 'Bay 4', 0, 50, 200,
     -12.00, 7580.00, 'EUR', 'OUT_OF_STOCK', 'Create PO', 1),
    ('HR-MOT-SM200', 'Servo motor SM-200', 'Warehouse B', 'B', 'Bay 2', 0, 30, 200,
     -8.00, 12400.00, 'EUR', 'OUT_OF_STOCK', 'Create PO', 2),
    ('PT-LCD-7', 'LCD panel 7" industrial', 'Warehouse C', 'C', 'Bay 6', 0, 40, 200,
     -4.00, 5840.00, 'EUR', 'OUT_OF_STOCK', 'Create PO', 3),
    ('NW-CONV-2M', 'Conveyor belt 2M', 'Warehouse B', 'B', 'Bay 1', 0, 10, 200,
     -2.00, 2600.00, 'EUR', 'OUT_OF_STOCK', 'Create PO', 4),
    ('PT-SEN-PS100', 'Pressure sensor PS-100', 'Warehouse B', 'B', 'Bay 3', 12, 80, 160,
     1.80, 16840.00, 'EUR', 'BELOW_REORDER', 'Create PO', 5),
    ('HR-PLC-XC3', 'PLC controller XC-300', 'Warehouse B', 'B', 'Bay 2', 18, 80, 160,
     2.40, 8420.00, 'EUR', 'BELOW_REORDER', 'Create PO', 6),
    ('HR-CONN-M12', 'M12 industrial connector', 'Warehouse B', 'B', 'Bay 5', 142, 500, 625,
     6.20, 2840.00, 'EUR', 'BELOW_REORDER', 'Schedule', 7),
    ('NW-WHEEL-12', 'Steel wheel 12" heavy duty', 'Warehouse C', 'C', 'Bay 2', 480, 50, 500,
     240.00, 18200.00, 'EUR', 'OVERSTOCK', 'Liquidate', 8);
