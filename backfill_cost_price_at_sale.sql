UPDATE sale_item si
JOIN product p ON p.id = si.product_id
SET si.cost_price_at_sale = p.cost_price
WHERE si.cost_price_at_sale IS NULL;
