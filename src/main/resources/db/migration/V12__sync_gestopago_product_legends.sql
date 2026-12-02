-- Synchronize product legends with the supplied Redis catalog snapshot.
UPDATE gestopago_productos AS p
SET descripcion = v.legend
FROM (VALUES
    ('20160', 'Para cualquier duda o aclaracion, por favor pongase en contacto con Puntored a traves del correo contacto@puntored.mx. No olvides tener su ticket a la mano.
'),
    ('5896', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('5907', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('6433', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('6436', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('5898', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('487', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('469', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('486', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('488', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('19387', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('5950', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('18867', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('5949', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('5900', '¡Gracias por tu compra!
Canjea tus folios por entradas para funciones tradicionales de Cinepolis. Puedes hacerlo de estas dos formas:
1. En taquilla
Acude a cualquier complejo Cinepolis y presenta tu folio al personal de taquilla.
¡Listo! Recibe tus boletos y disfruta tu pelicula.
2. En linea
Ingresa a www.cinepolis.com.
Selecciona la pelicula, complejo y funcion que deseas.
Elige tus asientos.
Selecciona “Agregar folios y promociones” e ingresa el codigo de tu folio.
Selecciona la cantidad de boletos que deseas canjear.
¡Confirma y listo! Tus boletos estaran disponibles.
Importante: Tienes 90 dias a partir de tu compra para utilizar tus folios.
Tip: Conserva este comprobante y tus folios hasta completar el canje.
'),
    ('20019', 'El servicio es ofrecido por Nueva Elektra del Milenio, S.A., de C.V., consulta costos por servicio a previo a realizar tu operacion. Para cualquier aclaracion, comunicate al 55 5447 8868. Todos los Derechos de propiedad intelectual son propiedad de sus respectivos titulares.
'),
    ('19828', 'Para agregar saldo a tu cuenta de Epic, canjea el codigo pin en epicgames.com/redeem. 
   
  1. Visita www.epicgames.com/redeem 
  2. Ingresa tu codigo PIN y haz clic en ''Canjear''. 
  3. Inicia sesion en tu cuenta de Epic o crea una. 
  4. Revisa los detalles para asegurarte de que la cuenta de Epic y el nuevo saldo sean correctos y haz clic en ''Canjear ahora''. 
  5. ¡Ya agregaste saldo! Sigue las instrucciones para usarlo para la compra de monedas V, el Club, juegos y mucho mas.  
   
Si tienes problemas para canjear tu codigo, ve a epicgames.com/help. 
Requiere conexion a Internet, una cuenta de Epic valida y aceptar los terminos previamente. 
'),
    ('19829', 'Para agregar saldo a tu cuenta de Epic, canjea el codigo pin en epicgames.com/redeem. 
   
  1. Visita www.epicgames.com/redeem 
  2. Ingresa tu codigo PIN y haz clic en ''Canjear''. 
  3. Inicia sesion en tu cuenta de Epic o crea una. 
  4. Revisa los detalles para asegurarte de que la cuenta de Epic y el nuevo saldo sean correctos y haz clic en ''Canjear ahora''. 
  5. ¡Ya agregaste saldo! Sigue las instrucciones para usarlo para la compra de monedas V, el Club, juegos y mucho mas.  
   
Si tienes problemas para canjear tu codigo, ve a epicgames.com/help. 
Requiere conexion a Internet, una cuenta de Epic valida y aceptar los terminos previamente. 
'),
    ('19830', 'Para agregar saldo a tu cuenta de Epic, canjea el codigo pin en epicgames.com/redeem. 
   
  1. Visita www.epicgames.com/redeem 
  2. Ingresa tu codigo PIN y haz clic en ''Canjear''. 
  3. Inicia sesion en tu cuenta de Epic o crea una. 
  4. Revisa los detalles para asegurarte de que la cuenta de Epic y el nuevo saldo sean correctos y haz clic en ''Canjear ahora''. 
  5. ¡Ya agregaste saldo! Sigue las instrucciones para usarlo para la compra de monedas V, el Club, juegos y mucho mas.  
   
Si tienes problemas para canjear tu codigo, ve a epicgames.com/help. 
Requiere conexion a Internet, una cuenta de Epic valida y aceptar los terminos previamente. 
'),
    ('19080', 'Para cualquier duda o aclaracion con tu pago, puedes contactar al servicio de atencion ciudadana al: 070 o 800-506-3910 y 800-701-5131 o via WhatsApp al 8445394345. Para mas informacion visita:  https://coahuila.gob.mx/. Conserva tu comprobante de pago.
'),
    ('19814', ' El servicio es ofrecido por Nueva Elektra del Milenio, S.A., de C.V., consulta costos por servicio a previo a realizar tu operacion. Para cualquier aclaracion, comunicate al 55 5447 8868. Todos los Derechos de propiedad intelectual son propiedad de sus respectivos titulares.'),
    ('19855', 'Descarga Kaspersky Internet Security de https://latam.kaspersky.com/downloads , completa tu informacion e ingresa tu codigo de activacion para activar tu licencia de Kaspersky para un dispositivo por un ano.
'),
    ('19856', 'Descarga Kaspersky Internet Security de https://latam.kaspersky.com/downloads , completa tu informacion e ingresa tu codigo de activacion para activar tu licencia de Kaspersky para un dispositivo por un ano.
'),
    ('19857', 'Descarga Kaspersky Internet Security de https://latam.kaspersky.com/downloads , completa tu informacion e ingresa tu codigo de activacion para activar tu licencia de Kaspersky para un dispositivo por un ano.
'),
    ('19858', 'Descarga Kaspersky Internet Security de https://latam.kaspersky.com/downloads , completa tu informacion e ingresa tu codigo de activacion para activar tu licencia de Kaspersky para un dispositivo por un ano.
'),
    ('19859', 'Descarga Kaspersky Internet Security de https://latam.kaspersky.com/downloads , completa tu informacion e ingresa tu codigo de activacion para activar tu licencia de Kaspersky para un dispositivo por un ano.
'),
    ('19852', 'Descarga Kaspersky Internet Security de https://latam.kaspersky.com/downloads , completa tu informacion e ingresa tu codigo de activacion para activar tu licencia de Kaspersky para un dispositivo por un ano.
'),
    ('19853', 'Descarga Kaspersky Internet Security de https://latam.kaspersky.com/downloads , completa tu informacion e ingresa tu codigo de activacion para activar tu licencia de Kaspersky para un dispositivo por un ano.
'),
    ('19854', 'Descarga Kaspersky Internet Security de https://latam.kaspersky.com/downloads , completa tu informacion e ingresa tu codigo de activacion para activar tu licencia de Kaspersky para un dispositivo por un ano.
'),
    ('19377', 'Descarga Kaspersky Internet Security de https://latam.kaspersky.com/downloads , completa tu informacion e ingresa tu codigo de activacion para activar tu licencia de Kaspersky para un dispositivo por un ano.
'),
    ('19601', 'Para cualquier duda o aclaracion con tu pago, comunicate al servicio de Atencion a clientes al telefono 073.
'),
    ('19735', 'Para cualquier duda o aclaracion con tu pago, comunicate al servicio de Atencion a clientes al telefono 073.
'),
    ('20182', 'Para cualquier duda o aclaracion, por favor pongase en contacto con Puntored a traves del correo contacto@puntored.mx. No olvides tener su ticket a la mano.
'),
    ('19918', 'El servicio es ofrecido por Nueva Elektra del Milenio, S.A., de C.V., consulta costos por servicio a previo a realizar tu operacion. Para cualquier aclaracion, comunicate al 55 5447 8868. Todos los Derechos de propiedad intelectual son propiedad de sus respectivos titulares.
'),
    ('20111', 'Declaracion bajo protesta de decir verdad
Mediante la realizacion de la presente operacion  de envio de recursos  declaro bajo protesta de decir verdad que (i) actuo en nombre y por cuenta propia y que el origen de los recursos son de mi propiedad y de procedencia licita;  (ii) consiento el tratamiento de mis datos personales,  y (iii) acepto lo dispuesto en los Terminos y Condiciones aplicables al envio de recursos, mismos que pude consultar en https://puntored.mx.
Aviso de Privacidad
Punto Red Transmisor, S.A. de C.V. (el “Responsable”), con domicilio en Avenida Insurgentes Sur 1228, Interior Oficina 105, Tlacoquemecatl, Benito Juarez, Ciudad de Mexico, Codigo Postal 03200 (el “Domicilio”), utilizara sus datos personales recabados a efecto de prestar los servicios de transmision de dinero solicitados, asi como dar cumplimiento a la relacion juridica que tenemos con Usted. Para mayor informacion acerca del tratamiento y de los derechos que puede hacer valer, usted puede acceder al aviso de privacidad integral a traves de: https://puntored.mx. 
Advertencias para evitar fraudes al consumidor: 
*No comparta los datos del envio a una persona distinta al beneficiario.
*Nunca envie dinero a un desconocido por instrucciones de alguien que no conoce.
*Nunca envie dinero con la promesa de recibir un premio por haber ganado una loteria o sorteo, o para procesar una tarjeta de credito o prestamo.

Estimado cliente
Conserve este comprobante para cualquier duda o aclaracion. Si tiene una duda o aclaracion favor de comunicarse al correo eletronico contacto@puntored.mx  o Whatsapp: +52 (565) 122-4276
Punto Red Transmisor, S.A. de C.V. es un transmisor de dinero registrado ante la Comision Nacional Bancaria y de Valores bajo el numero de registro 22477 de fecha 8 de julio de 2024.
'),
    ('20056', 'El servicio es ofrecido por Nueva Elektra del Milenio, S.A., de C.V., consulta costos por servicio a previo a realizar tu operacion. Para cualquier aclaracion, comunicate al 55 5447 8868. Todos los Derechos de propiedad intelectual son propiedad de sus respectivos titulares.
'),
    ('20057', 'El servicio es ofrecido por Nueva Elektra del Milenio, S.A., de C.V., consulta costos por servicio a previo a realizar tu operacion. Para cualquier aclaracion, comunicate al 55 5447 8868. Todos los Derechos de propiedad intelectual son propiedad de sus respectivos titulares.
'),
    ('19784', 'El servicio es ofrecido por Nueva Elektra del Milenio, S.A., de C.V., consulta costos por servicio a previo a realizar tu operacion. Para cualquier aclaracion, comunicate al 55 5447 8868. Todos los Derechos de propiedad intelectual son propiedad de sus respectivos titulares.
'),
    ('19815', 'El servicio es ofrecido por Nueva Elektra del Milenio, S.A., de C.V., consulta costos por servicio a previo a realizar tu operacion. Para cualquier aclaracion, comunicate al 55 5447 8868. Todos los Derechos de propiedad intelectual son propiedad de sus respectivos titulares.
'),
    ('19834', 'El servicio es ofrecido por Nueva Elektra del Milenio, S.A., de C.V., consulta costos por servicio a previo a realizar tu operacion. Para cualquier aclaracion, comunicate al 55 5447 8868. Todos los Derechos de propiedad intelectual son propiedad de sus respectivos titulares.
')
) AS v(codigo_producto, legend)
WHERE p.codigo_producto = v.codigo_producto
  AND p.descripcion IS DISTINCT FROM v.legend;
