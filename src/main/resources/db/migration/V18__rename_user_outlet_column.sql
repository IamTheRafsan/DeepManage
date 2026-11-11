-- V18: Rename user_outlet column to outlet_id in user_outlet table
-- Aligns database schema with User entity mapping (inverseJoinColumns = @JoinColumn(name = "outlet_id"))

ALTER TABLE user_outlet RENAME COLUMN user_outlet TO outlet_id;

