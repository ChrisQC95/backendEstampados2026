-- KPI persistidos para el portal del transportista.
-- La cifra se deriva de paradas ENTREGADO y calificaciones existentes.
ALTER TABLE public.conductores
    ADD COLUMN IF NOT EXISTS transportista_usuario_id bigint,
    ADD COLUMN IF NOT EXISTS entregas_realizadas bigint NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS satisfaccion numeric(3,2) NOT NULL DEFAULT 0.00;

CREATE UNIQUE INDEX IF NOT EXISTS uq_conductores_transportista_usuario
    ON public.conductores (transportista_usuario_id)
    WHERE transportista_usuario_id IS NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'conductores_transportista_usuario_id_fkey'
    ) THEN
        ALTER TABLE public.conductores
            ADD CONSTRAINT conductores_transportista_usuario_id_fkey
            FOREIGN KEY (transportista_usuario_id) REFERENCES public.usuarios(id);
    END IF;
END $$;

UPDATE public.conductores c
SET entregas_realizadas = k.entregas
FROM (
    SELECT d.conductor_id, count(DISTINCT dp.pedido_tienda_id)::bigint AS entregas
    FROM public.despachos d
    JOIN public.despacho_pedidos dp ON dp.despacho_id = d.id
    WHERE upper(dp.estado) = 'ENTREGADO'
    GROUP BY d.conductor_id
) k
WHERE c.id = k.conductor_id;

UPDATE public.conductores c
SET satisfaccion = coalesce(k.promedio, 0.00)
FROM (
    SELECT d.conductor_id, avg(pc.puntuacion)::numeric(3,2) AS promedio
    FROM public.despachos d
    JOIN public.despacho_pedidos dp ON dp.despacho_id = d.id AND upper(dp.estado) = 'ENTREGADO'
    JOIN public.pedido_entrega_calificaciones pc ON pc.pedido_tienda_id = dp.pedido_tienda_id
    GROUP BY d.conductor_id
) k
WHERE c.id = k.conductor_id;
