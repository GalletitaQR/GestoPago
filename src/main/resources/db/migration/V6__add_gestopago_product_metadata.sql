ALTER TABLE gestopago_productos
    ADD COLUMN IF NOT EXISTS id_servicio INTEGER,
    ADD COLUMN IF NOT EXISTS id_cat_tipo_servicio INTEGER,
    ADD COLUMN IF NOT EXISTS tipo_front INTEGER,
    ADD COLUMN IF NOT EXISTS has_digito_verificador BOOLEAN,
    ADD COLUMN IF NOT EXISTS show_ayuda BOOLEAN,
    ADD COLUMN IF NOT EXISTS tipo_referencia VARCHAR(50);
