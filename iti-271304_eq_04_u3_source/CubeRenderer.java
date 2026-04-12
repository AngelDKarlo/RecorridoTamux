package com.upv.pm_2022.sep_dic.capitulo3_vrcardboard;


import android.content.Context;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.widget.TextView;
import android.widget.Toast;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Stack;
import java.util.concurrent.TimeUnit;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;


public class CubeRenderer implements GLSurfaceView.Renderer, SensorEventListener {

    SensorManager sensorManager;
    Sensor rotationVectorSensor;

    /**
     * Rotation increment per frame.
     */
    public static final float CUBE_ROTATION_INCREMENT = 0.1f;
    //private static final float CUBE_ROTATION_INCREMENT = 0.6f;

    /**
     * The refresh rate, in frames per second.
     */
    private static final int REFRESH_RATE_FPS = 60;

    /**
     * The duration, in milliseconds, of one frame.
     */
    private static final float FRAME_TIME_MILLIS = TimeUnit.SECONDS.toMillis(1) / REFRESH_RATE_FPS;

    private final Context mActivityContext;

    //Matrices Necesarios
    private float[] inicioMatrix;
    float[] g_viewMatrix;
    float[] g_projectionMatrix;
    private float[] g_mvpMatrix;
    private float[] g_modelMatrix;

    //Metodos para hacer push y pop Matrix
    Stack<float[]> pila = new Stack<>();

    public void pushMatrix(float [] m){
        float[] m2 = new float[16];
        System.arraycopy(m,0,m2,0,16);
        pila.push(m2);
    }



    public float[] popMatrix(){
        return pila.pop();
    }

    //Buffers para las posiciones y texturas
    private FloatBuffer mPositions;
    private FloatBuffer mTextureCoordinates;

    /** This will be used to pass in the transformation matrix. */
    private int mMvpMatrixHandle;

    /** This will be used to pass in the texture. */
    private int mTextureUniformHandle;

    /** This will be used to pass in model position information. */
    private int mPositionHandle;

    /** This will be used to pass in model texture coordinate information. */
    private int mTextureCoordinateHandle;

    /** How many bytes per float. */
    private final int mBytesPerFloat = 4;

    /** Size of the position data in elements. */
    private final int mPositionDataSize = 3;

    /** Size of the texture coordinate data in elements. */
    private final int mTextureCoordinateDataSize = 2;

    /** This is a handle to our cube shading program. */
    private int mProgramHandle;

    /** Texturas TAMUX */
    // Texturas exteriores
    private int textura_cesped = 0;
    private int textura_cielo = 0;
    private int textura_cielo_enfrente = 0;
    private int textura_cielo_atras = 0;
    private int textura_cielo_derecha = 0;
    private int textura_cielo_izquierda = 0;
    private int textura_pared_exterior = 0;  // Paredes exteriores del museo (crema)
    private int textura_piso_exterior = 0;   // Piso exterior / escalones
    private int textura_puerta_entrada = 0;  // Puerta principal
    private int textura_escalon = 0;         // Contrafuerte de cada escalon
    private int textura_pared_sala1 = 0;     // Paredes interiores Sala 1
    private int textura_piso_sala1 = 0;      // Piso interior Sala 1
    private int textura_techo_sala1 = 0;     // Techo Sala 1
    private int textura_vitrina = 0;         // Vitrinas / exhibidores
    private int textura_logo = 0;            // Logo del museo en la fachada
    private int gll = 0;
    private int u_MvpMatrix = 0;

    // Variables para hacer la vista dual
    public static float screenWidth;
    public static float screenHeight;

    float PI = 3.1415926535897932384626433832795f;
    float PIdiv180 = (PI/180.0f);

    float RotatedX;
    float RotatedY;
    float RotatedZ;

    public float[] Position;
    public float[] ViewDir;
    public float[] RightVector;
    public float[] UpVector;

    private float[] rotationMatrix = new float[16];


    private float[] calcularCoordenadasMinimapa(float[] posicion, float anchoMapa, float altoMapa) {
        float xRelativo = (posicion[0] / anchoMapa) * 2.0f - 1.0f; // Normalizar a [-1, 1]
        float zRelativo = (posicion[2] / altoMapa) * 2.0f - 1.0f; // Normalizar a [-1, 1]
        return new float[]{xRelativo, zRelativo}; // Nota: usamos Z porque Y es la altura
    }

    private void dibujarPuntero(float x, float y) {
        // Coordenadas para un triángulo (flecha)
        final float[] vertices = {
                x, y + 0.05f, 0.0f,   // Punto superior
                x - 0.05f, y - 0.05f, 0.0f, // Esquina inferior izquierda
                x + 0.05f, y - 0.05f, 0.0f  // Esquina inferior derecha
        };

        // Sin textura (solo color sólido)
        GLES20.glDisableVertexAttribArray(mTextureCoordinateHandle);
        GLES20.glVertexAttribPointer(mPositionHandle, 3, GLES20.GL_FLOAT, false, 0,
                ByteBuffer.allocateDirect(vertices.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(vertices).position(0));
        GLES20.glEnableVertexAttribArray(mPositionHandle);

        // Color del puntero (rojo, por ejemplo)
        GLES20.glUniform4f(GLES20.glGetUniformLocation(mProgramHandle, "u_Color"), 1.0f, 0.0f, 0.0f, 1.0f);

        // Dibujar el triángulo (flecha)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3);

        // Restaurar configuración de textura
        GLES20.glEnableVertexAttribArray(mTextureCoordinateHandle);
    }


    private int texturaMinimapa = 0;
    private int texturaMinimapa_entrada = 0;
    private int texturaMinimapa_escalinatas = 0;
    private int texturaMinimapa_sala1 = 0;

    public CubeRenderer(final Context activityContext) {
        mActivityContext = activityContext;

        sensorManager = (SensorManager) activityContext.getSystemService(Context.SENSOR_SERVICE);
        rotationVectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);

        Log.d("Purito","Incializacion Cube Renderer");

        //Matrices
        inicioMatrix = new float[16];
        g_modelMatrix = new float[16];
        g_mvpMatrix = new float[16];
        g_viewMatrix = new float[16];
        g_projectionMatrix = new float[16];

        Matrix.setLookAtM(g_viewMatrix, 0, 0.0f, 0.0f, -3.5f, 0.0f, 1.0f, 0.0f, 0.0f, 0.0f, 0.0f);

        RotatedX = 0.0f;
        RotatedY = 0.0f;
        RotatedZ = 0.0f;

        Position = new float[3];
        Position[0] = 0.0f;
        Position[1] = 0.0f;
        Position[2] = 0.0f;

        ViewDir = new float[3];
        ViewDir[0] = 0.0f;
        ViewDir[1] = 0.0f;
        ViewDir[2] = -1.0f;

        RightVector =  new float[3];
        RightVector[0] = 1.0f;
        RightVector[1] = 0.0f;
        RightVector[2] = 0.0f;

        UpVector =  new float[3];
        UpVector[0] = 0.0f;
        UpVector[1] = 1.0f;
        UpVector[2] = 0.0f;



        MoveForward(-100.0f);
        MoveUpward(10.0f);
        StrafeRight(100.0f);


    }


    // Lista de ubicaciones predefinidas
    private List<float[]> ubicaciones = Arrays.asList(
            new float[]{100.0f, 10.0f, 80.0f},    // Entrada del TAMUX
            new float[]{100.0f, 18.0f, -80.0f},   // Escalinatas
            new float[]{100.0f, 35.0f, -180.0f}   // Sala 1
    );

    // Lista de direcciones para cada ubicación
    private List<float[]> direcciones = Arrays.asList(
            new float[]{0.0f, 0.0f, -1.0f}, // Mirando hacia la Entrada
            new float[]{0.0f, 0.0f, -1.0f}, // Mirando hacia las Escalinatas
            new float[]{0.0f, 0.0f, -1.0f}  // Mirando dentro de la Sala 1
    );

    public void ajustarVistaInicial() {
        float[] rotationMatrix = new float[16];
        Matrix.setIdentityM(rotationMatrix, 0);

        // Rotar 90 grados en el eje X para mirar al horizonte
        ViewDir[0] = 0.98f;
        ViewDir[1] = 0.0f;
        ViewDir[2] = 0.0f;


        // Aplica la rotación inicial
        actualizar_vista_con_matriz(rotationMatrix);
    }

    public void mostrarToastConDuracion(Context context, String mensaje, int duracionEnMilisegundos) {
        // Crear el Toast
        Toast toast = new Toast(context);
        TextView textView = new TextView(context);
        textView.setText(mensaje);
        textView.setBackgroundColor(Color.BLACK);
        textView.setTextColor(Color.WHITE);
        textView.setPadding(20, 10, 20, 10);
        textView.setGravity(Gravity.CENTER);

        toast.setView(textView);
        toast.setDuration(Toast.LENGTH_SHORT);
        toast.show();

        // Ocultar el Toast manualmente después de la duración
        new Handler(Looper.getMainLooper()).postDelayed(toast::cancel, duracionEnMilisegundos);
    }



    // Índice para rastrear la ubicación actual
    private int indiceUbicacion = 0;

    public void NextPosicion() {
        RotatedX = 0.0f;
        RotatedY = 0.0f;
        RotatedZ = 0.0f;

        Position = new float[3];

        // Selecciona la ubicación actual de la lista
        float[] nuevaPosicion = ubicaciones.get(indiceUbicacion);

        // Asigna la nueva posición
        Position[0] = nuevaPosicion[0];
        Position[1] = nuevaPosicion[1];
        Position[2] = nuevaPosicion[2];

        float[] nuevaDireccion = direcciones.get(indiceUbicacion);
        ViewDir[0] = nuevaDireccion[0];
        ViewDir[1] = nuevaDireccion[1];
        ViewDir[2] = nuevaDireccion[2];

        switch (indiceUbicacion){
            case 0:
                mostrarToastConDuracion(mActivityContext, "Estás en la Entrada", 1000);
                break;
            case 1:
                mostrarToastConDuracion(mActivityContext, "Estás en las Escalinatas", 1000);
                break;
            case 2:
                mostrarToastConDuracion(mActivityContext, "Estás en la Sala 1", 1000);
                break;
        }
        // Incrementa el índice para la próxima vez
        indiceUbicacion++;
        if (indiceUbicacion >= ubicaciones.size()) {
            indiceUbicacion = 0;
        }

        RightVector = new float[3];
        RightVector[0] = 1.0f;
        RightVector[1] = 0.0f;
        RightVector[2] = 0.0f;

        UpVector = new float[3];
        UpVector[0] = 0.0f;
        UpVector[1] = 1.0f;
        UpVector[2] = 0.0f;
    }

    public void ReiniciarPosiciones () {
        RotatedX = 0.0f;
        RotatedY = 0.0f;
        RotatedZ = 0.0f;

        indiceUbicacion = 0;

        Position = new float[3];
        Position[0] = 100.0f;
        Position[1] = 10.0f;
        Position[2] = 80.0f;
        mostrarToastConDuracion(mActivityContext, "Estás en la Entrada", 1000);

        ViewDir = new float[3];
        ViewDir[0] = 0.0f;
        ViewDir[1] = 0.0f;
        ViewDir[2] = -1.0f;

        RightVector =  new float[3];
        RightVector[0] = 1.0f;
        RightVector[1] = 0.0f;
        RightVector[2] = 0.0f;

        UpVector =  new float[3];
        UpVector[0] = 0.0f;
        UpVector[1] = 1.0f;
        UpVector[2] = 0.0f;

    }

    private void dibujarMinimapa() {
        // Renderizar el minimapa (visor izquierdo)
        GLES20.glViewport(40, (int) screenHeight - 250, 200, 200);
        GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f); // Fondo negro
        Matrix.setIdentityM(g_mvpMatrix, 0);
        renderizarMinimapa();

        // Calcular la posición del usuario en el minimapa
        float[] coordMinimapa = calcularCoordenadasMinimapa(Position, 1000.0f, 1000.0f); // Ajusta el tamaño del mundo
        dibujarPuntero(coordMinimapa[0], coordMinimapa[1]);

        // Renderizar el minimapa (visor derecho)
        GLES20.glViewport((int) screenWidth + 80, (int) screenHeight - 250, 200, 200);
        Matrix.setIdentityM(g_mvpMatrix, 0);
        renderizarMinimapa();

        // Dibujar el puntero en el visor derecho
        dibujarPuntero(coordMinimapa[0], coordMinimapa[1]);

        Log.d("CoordenadasMinimapa", String.valueOf(Position[0]) + " " + String.valueOf(Position[1]) + " " + String.valueOf(Position[2]));
        Log.d("DireccionMinimapa", String.valueOf(ViewDir[0]) + " " + String.valueOf(ViewDir[1]) + " " + String.valueOf(ViewDir[2]));
    }


    // Método que renderiza el minimapa
    private void renderizarMinimapa() {
        // Coordenadas para un cuadrado 2D
        final float[] vertices = {
                -1.0f, -1.0f, 0.0f,
                1.0f, -1.0f, 0.0f,
                -1.0f,  1.0f, 0.0f,
                1.0f,  1.0f, 0.0f
        };

        final float[] texturas = {
                1.0f, 0.0f, // Parte superior derecha
                0.0f, 0.0f, // Parte superior izquierda
                1.0f, 1.0f, // Parte inferior derecha
                0.0f, 1.0f  // Parte inferior izquierda
        };

        switch (indiceUbicacion){
            case 0:
                texturaMinimapa = texturaMinimapa_entrada;
                break;
            case 1:
                texturaMinimapa = texturaMinimapa_escalinatas;
                break;
            case 2:
                texturaMinimapa = texturaMinimapa_sala1;
                break;
        }
        cargarPosicion_Textura(vertices, texturas, texturaMinimapa);
        GLES20.glUniformMatrix4fv(mMvpMatrixHandle, 1, false, g_mvpMatrix, 0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    private void dibujarContornoLados() {
        // Coordenadas para el borde izquierdo
        final float[] verticesIzquierda = {
                -1.0f, -1.0f, 0.0f,  // Inferior izquierdo
                -0.8f, -1.0f, 0.0f,  // Inferior derecho (lado izquierdo)
                -1.0f,  1.0f, 0.0f,  // Superior izquierdo
                -0.8f,  1.0f, 0.0f   // Superior derecho (lado izquierdo)
        };

        // Coordenadas para el borde derecho
        final float[] verticesDerecha = {
                0.8f, -1.0f, 0.0f,   // Inferior izquierdo (lado derecho)
                1.0f, -1.0f, 0.0f,   // Inferior derecho
                0.8f,  1.0f, 0.0f,   // Superior izquierdo (lado derecho)
                1.0f,  1.0f, 0.0f    // Superior derecho
        };

        // Dibujar el borde izquierdo
        dibujarBorde(verticesIzquierda);

        // Dibujar el borde derecho
        dibujarBorde(verticesDerecha);
    }

    private void dibujarBorde(float[] vertices) {
        // Buffer para los vértices
        FloatBuffer vertexBuffer = ByteBuffer.allocateDirect(vertices.length * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer();
        vertexBuffer.put(vertices).position(0);

        GLES20.glUseProgram(mProgramHandle); // Usa el programa adecuado

        // Establecer color negro
        GLES20.glUniform4f(GLES20.glGetUniformLocation(mProgramHandle, "u_Color"), 0.0f, 0.0f, 0.0f, 1.0f);

        // Configura la posición de los vértices
        GLES20.glVertexAttribPointer(mPositionHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer);
        GLES20.glEnableVertexAttribArray(mPositionHandle);

        // Dibujar el rectángulo (borde negro)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        GLES20.glDisableVertexAttribArray(mPositionHandle);
    }




    private void dibujarBordeNegro() {
        // Coordenadas para un borde negro alrededor de la vista
        final float[] vertices = {
                -1.0f, -1.0f, 0.0f,  // Inferior izquierdo
                1.0f, -1.0f, 0.0f,  // Inferior derecho
                -1.0f,  1.0f, 0.0f,  // Superior izquierdo
                1.0f,  1.0f, 0.0f   // Superior derecho
        };

        // Buffer para los vértices
        FloatBuffer vertexBuffer = ByteBuffer.allocateDirect(vertices.length * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer();
        vertexBuffer.put(vertices).position(0);

        GLES20.glUseProgram(mProgramHandle); // Usa el programa adecuado

        // Establecer color negro
        GLES20.glUniform4f(GLES20.glGetUniformLocation(mProgramHandle, "u_Color"), 0.0f, 0.0f, 0.0f, 1.0f);

        // Configura la posición de los vértices
        GLES20.glVertexAttribPointer(mPositionHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer);
        GLES20.glEnableVertexAttribArray(mPositionHandle);

        // Dibujar el rectángulo (borde negro)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        GLES20.glDisableVertexAttribArray(mPositionHandle);
    }


    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        Log.d("Purito","Creando Superficie");

        texturaMinimapa = generarTextura(R.drawable.map);
        texturaMinimapa_entrada = generarTextura(R.drawable.mapaa);
        texturaMinimapa_escalinatas = generarTextura(R.drawable.mapab);
        texturaMinimapa_sala1 = generarTextura(R.drawable.mapah);

        // Set the background frame color
        //GLES20.glClearColor(5.0f, 0.5f, 0.7f, 1.0f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);

        final String vertexShader = RawResourceReader.readTextFileFromRawResource(mActivityContext, R.raw.per_pixel_vertex_shader_tex_and_light);
        final String fragmentShader = RawResourceReader.readTextFileFromRawResource(mActivityContext, R.raw.per_pixel_fragment_shader_tex_and_light);

        final int vertexShaderHandle = ShaderHelper.compileShader(GLES20.GL_VERTEX_SHADER, vertexShader);
        final int fragmentShaderHandle = ShaderHelper.compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShader);

        mProgramHandle = ShaderHelper.createAndLinkProgram(vertexShaderHandle, fragmentShaderHandle,
                new String[] {"a_Position", "a_TexCoord",  "a_Color"});

        // Cargar texturas del TAMUX
        textura_cesped = generarTextura(R.drawable.cesped);
        textura_cielo = generarTextura(R.drawable.cielo);
        textura_cielo_enfrente = generarTextura(R.drawable.cielo_enfrente);
        textura_cielo_atras = generarTextura(R.drawable.cielo_atras);
        textura_cielo_derecha = generarTextura(R.drawable.cielo_derecha);
        textura_cielo_izquierda = generarTextura(R.drawable.cielo_izquierda);
        textura_pared_exterior = generarTextura(R.drawable.crema);
        textura_piso_exterior = generarTextura(R.drawable.pisoupv);
        textura_puerta_entrada = generarTextura(R.drawable.puerta1);
        textura_escalon = generarTextura(R.drawable.gris);
        textura_pared_sala1 = generarTextura(R.drawable.loby_pared);
        textura_piso_sala1 = generarTextura(R.drawable.loby_planta);
        textura_techo_sala1 = generarTextura(R.drawable.techo1);
        textura_vitrina = generarTextura(R.drawable.madera);
        textura_logo = generarTextura(R.drawable.logo_ext);

        Matrix.setIdentityM(g_mvpMatrix, 0);
        Matrix.setIdentityM(g_viewMatrix, 0);
        Matrix.setIdentityM(g_projectionMatrix, 0);
        actualizar_vista();

    }

    private int generarTextura(int textura){
        int t = TextureHelper.loadTexture(mActivityContext, textura);
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);

        return t;
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        // Set the OpenGL viewport to the same size as the surface.
        GLES20.glViewport(0, 0, width, height);
        screenHeight = height;
        screenWidth = width;
        // Create a new perspective projection matrix. The height will stay the same
        // while the width will vary as per aspect ratio.
        final float ratio = (float) width / height;
        final float left = -ratio;
        final float right = ratio;
        final float bottom = -1.0f;
        final float top = 1.0f;
        final float near = 1.0f;
        final float far = 5000.0f;

        Matrix.frustumM(g_projectionMatrix, 0, left, right, bottom, top, near, far);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        // Set our per-vertex lighting program.
        GLES20.glUseProgram(mProgramHandle);

        // Set program handles for cube drawing.
        mMvpMatrixHandle = GLES20.glGetUniformLocation(mProgramHandle, "u_MvpMatrix");
        mTextureUniformHandle = GLES20.glGetUniformLocation(mProgramHandle, "u_Sampler");
        mPositionHandle = GLES20.glGetAttribLocation(mProgramHandle, "a_Position");
        mTextureCoordinateHandle = GLES20.glGetAttribLocation(mProgramHandle, "a_TexCoord");

        actualizar_vista();

        Matrix.multiplyMM(g_modelMatrix, 0, g_projectionMatrix, 0, g_viewMatrix, 0);

        System.arraycopy(g_modelMatrix,0, inicioMatrix,0,16);

        // Se llaman los metodos para mostrar el cielo
        cielo();
        cielo_enfrente();
        cielo_atras();
        cielo_derecha();
        cielo_izquierda();

        base_cesped();

        entrada();

        Matrix.setIdentityM(g_modelMatrix, 0);
        System.arraycopy(inicioMatrix,0, g_modelMatrix,0,16);

        escalinatas();

        Matrix.setIdentityM(g_modelMatrix, 0);
        System.arraycopy(inicioMatrix,0, g_modelMatrix,0,16);

        sala1();

        dibujarMinimapa();

    }

    public void MoveForward(float Distance )
    {
        Position = suma(Position,multiplicacion(ViewDir,-Distance));
    }

    public void StrafeRight(float Distance )
    {
        Position = suma(Position,multiplicacion(RightVector,Distance));
    }

    public void MoveUpward( float Distance )
    {
        Position = suma(Position,multiplicacion(UpVector,Distance));
    }

    public void RotateX (float Angle)
    {
        RotatedX = Angle;

        //Rotate viewdir around the right vector:
        ViewDir = Normalize(suma(multiplicacion(ViewDir,(float)Math.cos(Angle*PIdiv180)),
                multiplicacion(UpVector,(float)Math.sin(Angle*PIdiv180))));

        //now compute the new UpVector (by cross product)
        UpVector = multiplicacion(CrossProduct(ViewDir, RightVector),-1);

    }

    public void RotateY (float Angle)
    {
        RotatedY = Angle;

        //Rotate viewdir around the up vector:
        ViewDir = Normalize(resta(multiplicacion(ViewDir,(float)Math.cos(Angle*PIdiv180)),
                multiplicacion(RightVector,(float)Math.sin(Angle*PIdiv180))));

        //now compute the new RightVector (by cross product)
        RightVector = CrossProduct(ViewDir, UpVector);
    }

    private float[] CrossProduct (float[] u, float[] v)
    {
        float[] resVector = new float[3];
        resVector[0] = u[1]*v[2] - u[2]*v[1];
        resVector[1] = u[2]*v[0] - u[0]*v[2];
        resVector[2] = u[0]*v[1] - u[1]*v[0];

        return resVector;
    }

    float GetF3dVectorLength(float[] v)
    {
        return (float)(Math.sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2]));
    }

    private float[] Normalize( float[] v)
    {
        float[] res = new float[3];
        float l = GetF3dVectorLength(v);
        if (l == 0.0f){
            res[0] = 0.0f;
            res[1] = 0.0f;
            res[2] = 0.0f;
        }else {
            res[0] = v[0] / l;
            res[1] = v[1] / l;
            res[2] = v[2] / l;
        }
        return res;
    }

    private float[] multiplicacion(float[] v,float r){
        float[] res = new float[3];
        res[0] = v[0]*r;
        res[1] = v[1]*r;
        res[2] = v[2]*r;
        return res;
    }

    private float[] suma(float[] v,float [] u){
        float[] res = new float[3];
        res[0] = v[0]+u[0];
        res[1] = v[1]+u[1];
        res[2] = v[2]+u[2];
        return res;
    }

    private float[] resta(float[] v,float [] u){
        float[] res = new float[3];
        res[0] = v[0]-u[0];
        res[1] = v[1]-u[1];
        res[2] = v[2]-u[2];
        return res;
    }


    public void Move(float[]  Direction)
    {
        Position = suma(Position, Direction);
    }

    public void actualizar_vista(){
        float[] ViewPoint = suma(Position,ViewDir);
        Matrix.setLookAtM(g_viewMatrix, 0,Position[0],Position[1],Position[2], ViewPoint[0],ViewPoint[1],ViewPoint[2], UpVector[0],UpVector[1],UpVector[2]);
    }

    public void cargarPosicion_Textura(float[] v, float[] vt, int textura){

        //Posiciones---------------------------------------------------------------------------------

        mPositions = ByteBuffer.allocateDirect(v.length * mBytesPerFloat).order(ByteOrder.nativeOrder()).asFloatBuffer();
        mPositions.put(v).position(0);

        // Pass in the position information
        mPositions.position(0);
        GLES20.glVertexAttribPointer(mPositionHandle, mPositionDataSize, GLES20.GL_FLOAT, false, 0, mPositions);

        GLES20.glEnableVertexAttribArray(mPositionHandle);

        //Textura-----------------------------------------------------------------------------------
        mTextureCoordinates = ByteBuffer.allocateDirect(vt.length * mBytesPerFloat)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
        mTextureCoordinates.put(vt).position(0);

        // Set the active texture unit to texture unit 0.
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);

        // Bind the texture to this unit.
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textura);

        // Tell the texture uniform sampler to use this texture in the shader by binding to texture unit 0.
        GLES20.glUniform1i(mTextureUniformHandle, 0);

        // Pass in the texture coordinate information
        mTextureCoordinates.position(0);
        GLES20.glVertexAttribPointer(mTextureCoordinateHandle, mTextureCoordinateDataSize, GLES20.GL_FLOAT, false, 0, mTextureCoordinates);

        GLES20.glEnableVertexAttribArray(mTextureCoordinateHandle);

        //----------------------------------------------------------------------------------------------

    }

    //Cuadrilatero parado en el eje de los X
    private void pared_X(int nosirve1, int nosirve2, double largo, double alto, int nosirve3, int texturaHandle) {
        System.arraycopy(g_modelMatrix, 0, g_mvpMatrix, 0, 16);

        //Coordenadas de la pared
        final float[] vertices = {
                0,              0,               0,
                0,              (float)alto,     0,
                (float)largo,   0,               0,
                (float)largo,   (float)alto,     0
        };

        //Coordenadas de la textura
        final float[] vertices_textura = {
                0.0f, 0.0f,
                0.0f, 1.0f,
                1.0f, 0.0f,
                1.0f, 1.0f
        };

        cargarPosicion_Textura(vertices, vertices_textura, texturaHandle);


        // Pass in the combined matrix.
        GLES20.glUniformMatrix4fv(mMvpMatrixHandle, 1, false, g_mvpMatrix, 0);

        int n = vertices.length / 3;

        // Draw the cube.
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, n);
    }


    //Cuadrilatero parado en el eje de los X
    private void pared_Z(int nosirve1, int nosirve2, double largo, double alto, int nosirve3, int texturaHandle) {
        System.arraycopy(g_modelMatrix, 0, g_mvpMatrix, 0, 16);

        //Coordenadas de la pared
        final float[] vertices = {
                0,     0,    0,
                0,     (float)alto, 0,
                0,     0,    (float)-largo,
                0,     (float)alto, (float)-largo
        };

        //Coordenadas de la textura
        final float[] vertices_textura = {
                0.0f, 0.0f,
                0.0f, 1.0f,
                1.0f, 0.0f,
                1.0f, 1.0f
        };


        cargarPosicion_Textura(vertices, vertices_textura, texturaHandle);


        // Pass in the combined matrix.
        GLES20.glUniformMatrix4fv(mMvpMatrixHandle, 1, false, g_mvpMatrix, 0);

        int n = vertices.length / 3;

        // Draw the cube.
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, n);
    }


    //Piso o techo
    private void piso_o_techo(int nosirve1, int nosirve2, double largo, double ancho, int nosirve3, int texturaHandle) {
        System.arraycopy(g_modelMatrix, 0, g_mvpMatrix, 0, 16);

        //Coordenadas de la pared
        final float[] vertices = {
                0,     0,    0,
                0,     0,    (float)-ancho,
                (float)largo, 0,    0,
                (float)largo, 0,    (float)-ancho
        };

        //Coordenadas de la textura
        final float[] vertices_textura = {
                0.0f, 0.0f,
                0.0f, 1.0f,
                1.0f, 0.0f,
                1.0f, 1.0f
        };


        cargarPosicion_Textura(vertices, vertices_textura, texturaHandle);


        // Pass in the combined matrix.
        GLES20.glUniformMatrix4fv(mMvpMatrixHandle, 1, false, g_mvpMatrix, 0);

        int n = vertices.length / 3;

        // Draw the cube.
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, n);
    }


    //Piso o techo
    private void piso_o_techo_especial(int nosirve1, int nosirve2, double x1, double z1, double x2, double z2, double x3, double z3, int nosirve3, int texturaHandle) {
        System.arraycopy(g_modelMatrix, 0, g_mvpMatrix, 0, 16);

        //Coordenadas de la pared
        final float[] vertices = {
                0,     0,    0,
                (float)x1,    0,   (float)z1,
                (float)x2,    0,   (float)z2,
                (float)x3,    0,   (float)z3
        };

        //Coordenadas de la textura
        final float[] vertices_textura = {
                0.0f, 0.0f,
                0.0f, 1.0f,
                1.0f, 0.0f,
                1.0f, 1.0f
        };


        cargarPosicion_Textura(vertices, vertices_textura, texturaHandle);


        // Pass in the combined matrix.
        GLES20.glUniformMatrix4fv(mMvpMatrixHandle, 1, false, g_mvpMatrix, 0);

        int n = vertices.length / 3;

        // Draw the cube.
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, n);
    }

    private void prisma_cuadrangularLOBY(int nosirve1, int nosirve2, double largo, double ancho, double alto, int nosirve3, int texturaHandle){

        //Cara frontal y trasera
        pared_X(nosirve1, nosirve2, largo, alto, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, 0,0, (float)-ancho);
        pared_X(nosirve1, nosirve2, largo, alto, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, 0,0, (float)ancho);

        //Cara izquierda
        pared_Z(nosirve1, nosirve2, ancho, alto, nosirve3, textura_pared_sala1);

        //Piso
        piso_o_techo(nosirve1, nosirve2, largo, ancho, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, (float)largo,0, 0);

        //Cara derecha
        pared_Z(nosirve1, nosirve2, ancho, alto, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, (float)-largo, (float)alto, 0);

        //Techo
        piso_o_techo(nosirve1, nosirve2, largo, ancho, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, 0, (float)-alto, 0);
    }


    private void prisma_cuadrangular(int nosirve1, int nosirve2, double largo, double ancho, double alto, int nosirve3, int texturaHandle) {
        //System.arraycopy(g_modelMatrix, 0, g_mvpMatrix, 0, 16);

        //Cara frontal y trasera
        pared_X(nosirve1, nosirve2, largo, alto, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, 0,0, (float)-ancho);
        pared_X(nosirve1, nosirve2, largo, alto, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, 0,0, (float)ancho);

        //Cara izquierda
        pared_Z(nosirve1, nosirve2, ancho, alto, nosirve3, texturaHandle);

        //Piso
        piso_o_techo(nosirve1, nosirve2, largo, ancho, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, (float)largo,0, 0);

        //Cara derecha
        pared_Z(nosirve1, nosirve2, ancho, alto, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, (float)-largo, (float)alto, 0);

        //Techo
        piso_o_techo(nosirve1, nosirve2, largo, ancho, nosirve3, texturaHandle);
        Matrix.translateM(g_modelMatrix, 0, 0, (float)-alto, 0);
    }


    //Para no escribir todoo de nuevo:v
    private void g_modelMatrix_translate(double x, double y, double z){
        Matrix.translateM(g_modelMatrix, 0, (float)x, (float)y, (float)z);
    }

    private void g_modelMatrix_rotate(double angulo, double x, double y, double z){
        Matrix.rotateM(g_modelMatrix, 0, (float)angulo, (float)x, (float)y ,(float)z);
    }


    //Edificios
    private void base_cesped(){
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(-500,-0.1f,700);
        piso_o_techo(gll, u_MvpMatrix, 3000, 3000, gll, textura_cesped);
        g_modelMatrix = popMatrix();
    }
    private void entrada() {
        // Cesped exterior frente al museo
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(-100, -0.1, 200);
        piso_o_techo(gll, u_MvpMatrix, 400, 250, gll, textura_cesped);
        g_modelMatrix = popMatrix();

        // Piso / pavimento de la entrada (camino hacia la puerta)
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(-10, 0, 150);
        piso_o_techo(gll, u_MvpMatrix, 220, 150, gll, textura_piso_exterior);
        g_modelMatrix = popMatrix();

        // Fachada - segmento izquierdo
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(0, 0, 0);
        pared_X(gll, u_MvpMatrix, 75, 80, gll, textura_pared_exterior);
        g_modelMatrix = popMatrix();

        // Fachada - segmento derecho
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(125, 0, 0);
        pared_X(gll, u_MvpMatrix, 75, 80, gll, textura_pared_exterior);
        g_modelMatrix = popMatrix();

        // Fachada - panel encima de la puerta
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(75, 40, 0);
        pared_X(gll, u_MvpMatrix, 50, 40, gll, textura_pared_exterior);
        g_modelMatrix = popMatrix();

        // Puerta de entrada
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(75, 0, 0.1);
        pared_X(gll, u_MvpMatrix, 50, 40, gll, textura_puerta_entrada);
        g_modelMatrix = popMatrix();

        // Logo del museo en la fachada
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(10, 55, 0.1);
        pared_X(gll, u_MvpMatrix, 55, 20, gll, textura_logo);
        g_modelMatrix = popMatrix();

        // Pared lateral izquierda exterior
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(0, 0, 0);
        pared_Z(gll, u_MvpMatrix, 160, 80, gll, textura_pared_exterior);
        g_modelMatrix = popMatrix();

        // Pared lateral derecha exterior
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(200, 0, 0);
        pared_Z(gll, u_MvpMatrix, 160, 80, gll, textura_pared_exterior);
        g_modelMatrix = popMatrix();

        // Techo / cornisa exterior
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(0, 80, 0);
        piso_o_techo(gll, u_MvpMatrix, 200, 20, gll, textura_pared_exterior);
        g_modelMatrix = popMatrix();
    }

    private void escalinatas() {
        // Pared izquierda de la caja de escaleras
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(30, 0, -40);
        pared_Z(gll, u_MvpMatrix, 130, 80, gll, textura_pared_exterior);
        g_modelMatrix = popMatrix();

        // Pared derecha de la caja de escaleras
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(170, 0, -40);
        pared_Z(gll, u_MvpMatrix, 130, 80, gll, textura_pared_exterior);
        g_modelMatrix = popMatrix();

        // Pared trasera (al fondo de las escaleras)
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(30, 30, -170);
        pared_X(gll, u_MvpMatrix, 140, 50, gll, textura_pared_exterior);
        g_modelMatrix = popMatrix();

        // Rellano inferior (frente a las escaleras)
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(30, 0, -40);
        piso_o_techo(gll, u_MvpMatrix, 140, 20, gll, textura_piso_exterior);
        g_modelMatrix = popMatrix();

        // Rellano superior (pasillo hacia Sala 1)
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(30, 30, -170);
        piso_o_techo(gll, u_MvpMatrix, 140, 30, gll, textura_piso_exterior);
        g_modelMatrix = popMatrix();

        // Escalones: 5 peldaños, cada uno 8 unidades de alto y 18 de fondo
        for (int i = 0; i < 5; i++) {
            // Contrafuerte (cara vertical del escalon)
            pushMatrix(g_modelMatrix);
            g_modelMatrix_translate(30, i * 6, -60 - i * 18);
            pared_X(gll, u_MvpMatrix, 140, 6, gll, textura_escalon);
            g_modelMatrix = popMatrix();

            // Huella (superficie horizontal del escalon)
            pushMatrix(g_modelMatrix);
            g_modelMatrix_translate(30, (i + 1) * 6, -60 - i * 18);
            piso_o_techo(gll, u_MvpMatrix, 140, 18, gll, textura_piso_exterior);
            g_modelMatrix = popMatrix();
        }
    }

    private void sala1() {
        // Piso interior
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(0, 30, -170);
        piso_o_techo(gll, u_MvpMatrix, 200, 200, gll, textura_piso_sala1);
        g_modelMatrix = popMatrix();

        // Techo
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(0, 80, -170);
        piso_o_techo(gll, u_MvpMatrix, 200, 200, gll, textura_techo_sala1);
        g_modelMatrix = popMatrix();

        // Pared frontal de la sala (con vano de acceso)
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(0, 30, -170);
        pared_X(gll, u_MvpMatrix, 30, 50, gll, textura_pared_sala1);
        g_modelMatrix = popMatrix();

        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(110, 30, -170);
        pared_X(gll, u_MvpMatrix, 90, 50, gll, textura_pared_sala1);
        g_modelMatrix = popMatrix();

        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(30, 60, -170);
        pared_X(gll, u_MvpMatrix, 80, 20, gll, textura_pared_sala1);
        g_modelMatrix = popMatrix();

        // Pared del fondo
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(0, 30, -370);
        pared_X(gll, u_MvpMatrix, 200, 50, gll, textura_pared_sala1);
        g_modelMatrix = popMatrix();

        // Pared lateral izquierda
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(0, 30, -170);
        pared_Z(gll, u_MvpMatrix, 200, 50, gll, textura_pared_sala1);
        g_modelMatrix = popMatrix();

        // Pared lateral derecha
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(200, 30, -170);
        pared_Z(gll, u_MvpMatrix, 200, 50, gll, textura_pared_sala1);
        g_modelMatrix = popMatrix();

        // Vitrina 1 (contra pared del fondo)
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(15, 30, -330);
        prisma_cuadrangular(gll, u_MvpMatrix, 50, 20, 30, gll, textura_vitrina);
        g_modelMatrix = popMatrix();

        // Vitrina 2 (contra pared del fondo)
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(85, 30, -330);
        prisma_cuadrangular(gll, u_MvpMatrix, 50, 20, 30, gll, textura_vitrina);
        g_modelMatrix = popMatrix();

        // Vitrina 3 (contra pared del fondo)
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(140, 30, -330);
        prisma_cuadrangular(gll, u_MvpMatrix, 50, 20, 30, gll, textura_vitrina);
        g_modelMatrix = popMatrix();
    }


    // Se crea y posiciona el cielo
    private void cielo(){
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(-500,700,700);
        piso_o_techo(gll, u_MvpMatrix, 3000, 3000, gll, textura_cielo);
        g_modelMatrix = popMatrix();
    }

    private void cielo_enfrente(){
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(-500,-200,700);
        pared_X(gll,u_MvpMatrix,3000,1000,gll,textura_cielo_enfrente);
        g_modelMatrix = popMatrix();
    }

    private void cielo_atras(){
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(-500,-200,-2300);
        pared_X(gll,u_MvpMatrix,3000,1000,gll,textura_cielo_atras);
        g_modelMatrix = popMatrix();
    }

    private void cielo_derecha(){
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(-500,-200,700);
        pared_Z(gll, u_MvpMatrix, 3000, 1000, gll, textura_cielo_derecha);
        g_modelMatrix = popMatrix();
    }

    private void cielo_izquierda(){
        pushMatrix(g_modelMatrix);
        g_modelMatrix_translate(2500,-200,700);
        pared_Z(gll, u_MvpMatrix, 3000, 1000, gll, textura_cielo_izquierda);
        g_modelMatrix = popMatrix();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);

            actualizar_vista_con_matriz(rotationMatrix);

            float[] rotationMatrix = new float[16];
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
            Log.d("SensorData", "Rotation Matrix: " + Arrays.toString(rotationMatrix));
        }
    }

    private void actualizar_vista_con_matriz(float[] rotationMatrix) {
        // Dirección inicial hacia adelante (eje Z negativo)
        float[] initialView = {0, 1, 0, 0}; // La cámara mira hacia adelante
        float[] transformedView = new float[4];

        // Multiplicamos la matriz de rotación por el vector de vista inicial
        Matrix.multiplyMV(transformedView, 0, rotationMatrix, 0, initialView, 0);

        // Ahora asignamos los valores correctamente:
        // transformedView[0] = nuevo valor en el eje X
        // transformedView[1] = nuevo valor en el eje Y
        // transformedView[2] = nuevo valor en el eje Z// Ajusta esta sensibilidad para que la cámara suba/baje más suavemente


        // Corregimos la asignación de ViewDir según el sistema de coordenadas
        ViewDir[0] = transformedView[1];  // Eje X: dirección horizontal
        ViewDir[1] = -transformedView[0]; // Eje Y: dirección vertical
        ViewDir[2] = transformedView[2];  // Eje Z: dirección hacia adelante/atrás

        Log.d("Valores de Victa", -transformedView[0] + " .");
        // Actualizamos la vista
        actualizar_vista();
    }



    @Override
    public void onAccuracyChanged(Sensor sensor, int i) {

    }

    public void startSensors() {
        if (rotationVectorSensor != null) {
            sensorManager.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    public void stopSensors() {
        sensorManager.unregisterListener(this);
    }


}