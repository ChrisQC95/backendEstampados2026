# OSRM local para logística

El backend utiliza una instancia local de OSRM para que las coordenadas de origen y entrega no dependan del servidor de demostración público ni necesiten salir del equipo hacia un proveedor de rutas.

## Requisitos

- Docker Desktop instalado e iniciado con contenedores Linux.
- Conexión a Internet durante la primera preparación para descargar la imagen oficial de OSRM y el extracto PBF de OpenStreetMap de Perú (aprox. 245 MB).
- Espacio libre adicional para los datos de carreteras procesados. El tamaño depende del extracto y de la versión de OSRM.

## Crear e iniciar la instancia

Desde PowerShell:

```powershell
cd F:\Codigo\estampadosPROYECTO\Project-estampados\mype-backend
.\scripts\setup-osrm-peru.ps1
```

El script descarga y prepara el mapa una sola vez en `osrm-data/`, que no se incorpora al repositorio, e inicia OSRM en `http://localhost:5000`. El puerto está publicado únicamente en `127.0.0.1`.

Comprueba el servicio con una coordenada ficticia:

```powershell
Invoke-RestMethod -Uri 'http://localhost:5000/route/v1/driving/-77.03,-12.05;-77.02,-12.06?overview=false'
```

La respuesta debe incluir `code: Ok`. El backend apunta por defecto a `http://localhost:5000`; puedes sobrescribirlo para otro entorno con `OSRM_BASE_URL`.

## Operación

```powershell
docker compose -f docker-compose.osrm.yml logs -f
docker compose -f docker-compose.osrm.yml stop
docker compose -f docker-compose.osrm.yml start
docker compose -f docker-compose.osrm.yml down
```

`down` detiene y elimina el contenedor, pero conserva los datos del mapa en `osrm-data/`. Para descargar el PBF actualizado y reprocesar la red:

```powershell
.\scripts\setup-osrm-peru.ps1 -RefreshMap
```

La cobertura y frescura del ruteo dependen de la cartografía OpenStreetMap disponible para la región.

## Despliegue

En producción, aloja OSRM en la infraestructura de la empresa y limita el acceso al backend mediante una red privada/firewall. Define `OSRM_BASE_URL` con la dirección privada del servicio. No publiques el puerto 5000 directamente en Internet.
