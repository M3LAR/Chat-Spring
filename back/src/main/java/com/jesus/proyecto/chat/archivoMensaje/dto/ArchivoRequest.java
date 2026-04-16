package com.jesus.proyecto.chat.archivoMensaje.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ArchivoRequest {

    private String nombre;

    private String tipo;

    private int indice; // orden del archivo
}