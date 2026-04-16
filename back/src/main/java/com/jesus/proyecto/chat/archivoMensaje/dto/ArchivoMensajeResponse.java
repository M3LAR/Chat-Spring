package com.jesus.proyecto.chat.archivoMensaje.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArchivoMensajeResponse {

    private String url;

    private String nombre;

    private String tipo;
}
