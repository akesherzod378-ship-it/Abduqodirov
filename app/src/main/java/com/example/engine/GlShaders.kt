package com.example.engine

import android.opengl.GLES20
import android.util.Log

object GlShaders {

    // Ultra-fast mobile GLSL world shader with crystal-clear foreground sharpness, crisp contrast,
    // distant-only atmospheric fog (starting after 85m so nearby city/cars stay razor sharp!), and dynamic sunset/moonlight.
    private const val WORLD_VERT = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec3 aColor;
        attribute float aEmissive;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec3 vColor;
        varying float vEmissive;

        void main() {
            vec4 wp = uModel * vec4(aPosition, 1.0);
            vWorldPos = wp.xyz;
            vWorldNormal = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal;
            vColor = aColor;
            vEmissive = aEmissive;
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    private const val WORLD_FRAG = """
        precision mediump float;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uSkyAmbient;
        uniform vec3 uGroundAmbient;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uNightFactor;
        uniform float uSpecularPower;
        uniform float uTintAlpha;
        uniform vec3 uTintColor;
        uniform float uMuzzleFlash;
        uniform vec3 uMuzzlePos;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec3 vColor;
        varying float vEmissive;

        void main() {
            vec3 N = normalize(vWorldNormal);
            vec3 L = uSunDir;

            // Crisp hemisphere ambient + clear shadow readability
            vec3 ambient = mix(uGroundAmbient, uSkyAmbient, N.y * 0.5 + 0.5);

            // Clean directional sunlight / moonlight diffuse with crisp side separation
            float ndl = max(dot(N, L), 0.0);
            float wrap = max((dot(N, L) + 0.24) * 0.806, 0.0);
            vec3 diffuse = uSunColor * mix(ndl, wrap, 0.28);

            // Sharp specular glint on glossy cars, bronze statue, and water
            vec3 specular = vec3(0.0);
            if (uSpecularPower > 16.0 && ndl > 0.02) {
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 H = normalize(L + V);
                float nh = max(dot(N, H), 0.0);
                float s2 = nh * nh;
                float s4 = s2 * s2;
                float s16 = s4 * s4;
                s16 = s16 * s16;
                specular = uSunColor * (s16 * 0.44 * ndl);
            }

            vec3 baseColor = (uTintAlpha > 0.005) ? mix(vColor, uTintColor, uTintAlpha) : vColor;
            vec3 lightSum = ambient + diffuse;
            if (uMuzzleFlash > 0.05) {
                vec3 md = vWorldPos - uMuzzlePos;
                float dSq = dot(md, md);
                lightSum += vec3(1.0, 0.70, 0.25) * (uMuzzleFlash / (1.0 + dSq * 0.12));
            }

            vec3 lit = baseColor * lightSum + specular;

            // Emissive lights (windows, streetlamps, TV tower beacons) glow cleanly at sunset/night
            vec3 finalColor = lit;
            if (vEmissive > 0.02) {
                float emStrength = min(vEmissive * mix(0.28, 1.32, uNightFactor), 1.0);
                finalColor = mix(lit, baseColor * (1.06 + 0.65 * uNightFactor), emStrength);
            }

            // Clear-zone fog: ZERO haze under 85m so player, cars, and landmarks stay crystal clear!
            vec3 dv = uCamPos - vWorldPos;
            float distSq = dot(dv, dv);
            float clearDistSq = max(distSq - 7225.0, 0.0);
            float fogArg = clearDistSq * (uFogDensity * uFogDensity * 1.15);
            float fogFactor = clamp(1.0 - exp(-fogArg), 0.0, 0.92);
            finalColor = mix(finalColor, uFogColor, fogFactor);

            // Subtle crisp vibrance & contrast boost (fast ALU, zero pow())
            float luma = dot(finalColor, vec3(0.299, 0.587, 0.114));
            finalColor = mix(vec3(luma), finalColor, 1.12);
            gl_FragColor = vec4(clamp(finalColor * 1.03, 0.0, 1.0), 1.0);
        }
    """

    // Ultra-fast atmospheric Sky Dome Shader (zero atan() / expensive trig per pixel!)
    private const val SKY_VERT = """
        uniform mat4 uVPNoTrans;
        attribute vec3 aPosition;
        varying vec3 vDir;
        void main() {
            vDir = normalize(aPosition);
            vec4 pos = uVPNoTrans * vec4(aPosition, 1.0);
            gl_Position = pos.xyww;
        }
    """

    private const val SKY_FRAG = """
        precision mediump float;
        uniform vec3 uZenithColor;
        uniform vec3 uMidColor;
        uniform vec3 uHorizonColor;
        uniform vec3 uSunDir;
        uniform vec3 uMoonDir;
        uniform vec3 uSunDiscColor;
        uniform float uNightFactor;
        uniform float uSunsetFactor;
        uniform float uTime;

        varying vec3 vDir;

        void main() {
            vec3 dir = normalize(vDir);
            float h = clamp(dir.y, 0.0, 1.0);
            vec3 sky = mix(uHorizonColor, uMidColor, smoothstep(0.0, 0.30, h));
            sky = mix(sky, uZenithColor, smoothstep(0.20, 0.88, h));

            float sunDot = max(dot(dir, uSunDir), 0.0);
            float s2 = sunDot * sunDot;
            float horizonBand = max(1.0 - h * 2.8, 0.0);
            sky += vec3(1.0, 0.44, 0.14) * (s2 * horizonBand * horizonBand * uSunsetFactor * 0.88);

            if (uSunDir.y > -0.18) {
                float sunVis = smoothstep(-0.18, 0.05, uSunDir.y);
                float halo = s2 * s2 * s2 * 0.45;
                float disc = smoothstep(0.9980, 0.9993, sunDot);
                sky += uSunDiscColor * (halo + disc * 2.1) * sunVis;
            }

            float moonDot = max(dot(dir, uMoonDir), 0.0);
            if (uMoonDir.y > -0.05 && uNightFactor > 0.10) {
                float m2 = moonDot * moonDot;
                float moonVis = smoothstep(-0.05, 0.15, uMoonDir.y) * smoothstep(0.10, 0.65, uNightFactor);
                float moonHalo = m2 * m2 * m2 * 0.26;
                float moonDisc = smoothstep(0.9980, 0.9991, moonDot);
                sky += vec3(0.88, 0.94, 1.0) * (moonHalo + moonDisc * 1.4) * moonVis;
            }

            if (uNightFactor > 0.28 && h > 0.08) {
                vec2 starCell = floor(dir.xz * 82.0 / (h + 0.35));
                float rnd = fract(sin(dot(starCell, vec2(12.9898, 78.233))) * 43758.5453);
                if (rnd > 0.985) {
                    float twinkle = 0.72 + 0.28 * sin(uTime * 2.5 + rnd * 40.0);
                    sky += vec3(0.90, 0.94, 1.0) * (smoothstep(0.08, 0.26, h) * uNightFactor * twinkle * 0.95);
                }
            }

            gl_FragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
        }
    """

    private const val FX_VERT = """
        uniform mat4 uMVP;
        attribute vec3 aPosition;
        attribute vec3 aColor;
        varying vec3 vColor;
        void main() {
            vColor = aColor;
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    private const val FX_FRAG = """
        precision mediump float;
        uniform float uAlpha;
        varying vec3 vColor;
        void main() {
            gl_FragColor = vec4(vColor, uAlpha);
        }
    """

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("GlShaders", "Shader compile error: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    private fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("GlShaders", "Program link error: ${GLES20.glGetProgramInfoLog(prog)}")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    class WorldProgram {
        val id = linkProgram(WORLD_VERT, WORLD_FRAG)
        val aPosition = GLES20.glGetAttribLocation(id, "aPosition")
        val aNormal = GLES20.glGetAttribLocation(id, "aNormal")
        val aColor = GLES20.glGetAttribLocation(id, "aColor")
        val aEmissive = GLES20.glGetAttribLocation(id, "aEmissive")
        val uMVP = GLES20.glGetUniformLocation(id, "uMVP")
        val uModel = GLES20.glGetUniformLocation(id, "uModel")
        val uCamPos = GLES20.glGetUniformLocation(id, "uCamPos")
        val uSunDir = GLES20.glGetUniformLocation(id, "uSunDir")
        val uSunColor = GLES20.glGetUniformLocation(id, "uSunColor")
        val uSkyAmbient = GLES20.glGetUniformLocation(id, "uSkyAmbient")
        val uGroundAmbient = GLES20.glGetUniformLocation(id, "uGroundAmbient")
        val uFogColor = GLES20.glGetUniformLocation(id, "uFogColor")
        val uFogDensity = GLES20.glGetUniformLocation(id, "uFogDensity")
        val uNightFactor = GLES20.glGetUniformLocation(id, "uNightFactor")
        val uSpecularPower = GLES20.glGetUniformLocation(id, "uSpecularPower")
        val uTintAlpha = GLES20.glGetUniformLocation(id, "uTintAlpha")
        val uTintColor = GLES20.glGetUniformLocation(id, "uTintColor")
        val uMuzzleFlash = GLES20.glGetUniformLocation(id, "uMuzzleFlash")
        val uMuzzlePos = GLES20.glGetUniformLocation(id, "uMuzzlePos")
    }

    class SkyProgram {
        val id = linkProgram(SKY_VERT, SKY_FRAG)
        val aPosition = GLES20.glGetAttribLocation(id, "aPosition")
        val uVPNoTrans = GLES20.glGetUniformLocation(id, "uVPNoTrans")
        val uZenithColor = GLES20.glGetUniformLocation(id, "uZenithColor")
        val uMidColor = GLES20.glGetUniformLocation(id, "uMidColor")
        val uHorizonColor = GLES20.glGetUniformLocation(id, "uHorizonColor")
        val uSunDir = GLES20.glGetUniformLocation(id, "uSunDir")
        val uMoonDir = GLES20.glGetUniformLocation(id, "uMoonDir")
        val uSunDiscColor = GLES20.glGetUniformLocation(id, "uSunDiscColor")
        val uNightFactor = GLES20.glGetUniformLocation(id, "uNightFactor")
        val uSunsetFactor = GLES20.glGetUniformLocation(id, "uSunsetFactor")
        val uTime = GLES20.glGetUniformLocation(id, "uTime")
    }

    class FxProgram {
        val id = linkProgram(FX_VERT, FX_FRAG)
        val aPosition = GLES20.glGetAttribLocation(id, "aPosition")
        val aColor = GLES20.glGetAttribLocation(id, "aColor")
        val uMVP = GLES20.glGetUniformLocation(id, "uMVP")
        val uAlpha = GLES20.glGetUniformLocation(id, "uAlpha")
    }
}
