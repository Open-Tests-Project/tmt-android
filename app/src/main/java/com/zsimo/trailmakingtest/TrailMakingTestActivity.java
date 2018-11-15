package com.zsimo.trailmakingtest;

import java.util.ArrayList;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.Vibrator;
import android.preference.PreferenceManager;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.Chronometer;
import android.widget.RelativeLayout;
import android.widget.Toast;

public class TrailMakingTestActivity extends Activity implements
		OnSharedPreferenceChangeListener {

	static final int RAGGIO = 25;
	static final String PREFS_KEY = "PREFS_KEY";
	static final float VOL_ERROR = AudioManager.STREAM_MUSIC;
	static final float VOL_CORRECT = (float) (AudioManager.STREAM_MUSIC-0.2);
	// static final String KEY_PROVA_A_FINITA = "KEY_PROVA_A_FINITA";
	static final String KEY_CHRONO_A = "KEY_CHRONO_A";
	static final String KEY_CHRONO_B = "KEY_CHRONO_B";
	static final String KEY_NOME_PARTECIPANTE = "KEY_NOME_PARTECIPANTE";
	RelativeLayout relative_layout;
	Button button1, button2, button3, button4, button5, button6, button7,
			button8, button9, button10, button11, button12, button13, button14,
			button15, button16, button17, button18, button19, button20,
			button21, button22, button23, button24, button25;
	static int startX, startY, stopX, stopY, startXRosso, startYRosso,
			stopXRosso, stopYRosso;
	static boolean[] linee_tracciate = new boolean[26];
	static ArrayList<Integer> linee_rosse = new ArrayList<Integer>();
	LineaRossa LR;
	static boolean vibrazione, suono_errore, suono_corretto, schermo_grande, errore, tieni_traccia, lineaAmano;
	SharedPreferences shared_preference;
	static Chronometer chrono_A, chrono_B;
	static String chrono_A_text, chrono_B_text, nome_partecipante;
	SoundPool error, correct;
	int error_sound, correct_sound;
	Vibrator vibrator;
//	FileOutputStream fos_nome, fos_tempo_A, fos_tempo_B;
//	static final String NAME = "name";
//	static final String TEMPO_A = "tempo_A";
//	static final String TEMPO_B = "tempo_B";
	static int count = 1;
	static Button [] bottoni = new Button [25];
	MyView my_view;
	static final int DIALOG_SICURO_USCIRE = 27;

	 @Override
	 public void onConfigurationChanged(Configuration newConfig) {
	// super.onConfigurationChanged(newConfig);
	// setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
//		 final Display display = ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay();
//		    if (display.getRotation() == Surface.ROTATION_0 || display.getRotation() == Surface.ROTATION_180) {
//		    	if (VariabiliBooleane.prova_A_finita){
//		    		 setContentView(R.layout.main_b_grande);
//		    	}
//		       
//		    } else {
//		        setContentView(R.layout.home_l);
//		    }
	 }

	private void __init__() {
		relative_layout = (RelativeLayout) findViewById(R.id.relative_layout);
		button1 = (Button) findViewById(R.id.button1);
		button2 = (Button) findViewById(R.id.button2);
		button3 = (Button) findViewById(R.id.button3);
		button4 = (Button) findViewById(R.id.button4);
		button5 = (Button) findViewById(R.id.button5);
		button6 = (Button) findViewById(R.id.button6);
		button7 = (Button) findViewById(R.id.button7);
		button8 = (Button) findViewById(R.id.button8);
		button9 = (Button) findViewById(R.id.button9);
		button10 = (Button) findViewById(R.id.button10);
		button11 = (Button) findViewById(R.id.button11);
		button12 = (Button) findViewById(R.id.button12);
		button13 = (Button) findViewById(R.id.button13);
		button14 = (Button) findViewById(R.id.button14);
		button15 = (Button) findViewById(R.id.button15);
		button16 = (Button) findViewById(R.id.button16);
		button17 = (Button) findViewById(R.id.button17);
		button18 = (Button) findViewById(R.id.button18);
		button19 = (Button) findViewById(R.id.button19);
		button20 = (Button) findViewById(R.id.button20);
		button21 = (Button) findViewById(R.id.button21);
		button22 = (Button) findViewById(R.id.button22);
		button23 = (Button) findViewById(R.id.button23);
		button24 = (Button) findViewById(R.id.button24);
		button25 = (Button) findViewById(R.id.button25);
		for (int i = 0; i < linee_tracciate.length; i++) {
			linee_tracciate[i] = false;
		}
		vibrazione = shared_preference.getBoolean(getString(R.string.key_vibration), false);
		suono_errore = shared_preference.getBoolean(getString(R.string.key_suono_errore), false);
		suono_corretto = shared_preference.getBoolean(getString(R.string.key_suono_corretto), false);
		tieni_traccia = shared_preference.getBoolean(getString(R.string.key_tieni_traccia), false);
		lineaAmano = shared_preference.getBoolean(getString(R.string.key_linea_mano), false);
		SharedPreferences prefs = getSharedPreferences(PREFS_KEY,
				Context.MODE_PRIVATE);
		chrono_A_text = prefs.getString(KEY_CHRONO_A, "");
		chrono_B_text = prefs.getString(KEY_CHRONO_B, "");
		nome_partecipante = prefs.getString(KEY_NOME_PARTECIPANTE, "");
		chrono_A = (Chronometer) findViewById(R.id.chrono_a);
		chrono_B = (Chronometer) findViewById(R.id.chrono_b);
		error = new SoundPool(5, AudioManager.STREAM_MUSIC, 0);
		error_sound = error.load(this, R.raw.errore, 1);
		correct = new SoundPool(5, AudioManager.STREAM_MUSIC, 0);
		correct_sound = correct.load(this, R.raw.correct, 1);
		vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);	
	}

	private void __checkScreenResolution() {
		if (shared_preference.getString(getString(R.string.key_resolution), getString(R.string.schermo_grande))
				.contains("800")) {
			schermo_grande = true;
		} else {
			schermo_grande = false;
		}

		if (schermo_grande) {
			if (VariabiliBooleane.prova_A_finita) {
				setContentView(R.layout.main_b_grande);
			} else {
				setContentView(R.layout.main_schermo_grande);
			}
		} else {
			if (VariabiliBooleane.prova_A_finita) {
				setContentView(R.layout.main_b);
			} else {
				setContentView(R.layout.main);
			}
		}
	}

	private void __chek_and_Toast() {
		if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.FROYO) {
			if (shared_preference.getString(getString(R.string.key_resolution), getString(R.string.schermo_grande)
					).contains("800")) {
				if (getWindow().getWindowManager().getDefaultDisplay()
						.getWidth() <= 320
						&& getWindow().getWindowManager().getDefaultDisplay()
								.getRotation() == Surface.ROTATION_0
						|| getWindow().getWindowManager().getDefaultDisplay()
								.getRotation() == Surface.ROTATION_180) {
					Toast.makeText(
							getApplicationContext(),
							getString(R.string.schermopiccolo_risoluzionegrande),
							Toast.LENGTH_LONG).show();
				}
				if (getWindow().getWindowManager().getDefaultDisplay()
						.getWidth() <= 480
						&& getWindow().getWindowManager().getDefaultDisplay()
								.getRotation() == Surface.ROTATION_90
						|| getWindow().getWindowManager().getDefaultDisplay()
								.getRotation() == Surface.ROTATION_270) {
					Toast.makeText(
							getApplicationContext(),
							getString(R.string.schermopiccolo_risoluzionegrande),
							Toast.LENGTH_LONG).show();
				}
			} else {
				if (getWindow().getWindowManager().getDefaultDisplay()
						.getWidth() > 320						
						&& getWindow().getWindowManager().getDefaultDisplay()
								.getRotation() == Surface.ROTATION_0
						|| getWindow().getWindowManager().getDefaultDisplay()
								.getRotation() == Surface.ROTATION_180) {
					Toast.makeText(
							getApplicationContext(),
							getString(R.string.schermogrande_risoluzionepiccola),						
							Toast.LENGTH_LONG).show();
				}
				if (getWindow().getWindowManager().getDefaultDisplay()
						.getWidth() > 480
						&& getWindow().getWindowManager().getDefaultDisplay()
								.getRotation() == Surface.ROTATION_90
						|| getWindow().getWindowManager().getDefaultDisplay()
								.getRotation() == Surface.ROTATION_270) {
					Toast.makeText(
							getApplicationContext(),
							getString(R.string.schermogrande_risoluzionepiccola),
							Toast.LENGTH_LONG).show();
				}
			}
		} else {// per sistemi operativi precedenti a 2.2: getOrientation al
				// posto di getRotation
			if (shared_preference.getString(getString(R.string.key_resolution),
					getString(R.string.schermo_grande)).contains("800")) {
				if (getWindow().getWindowManager().getDefaultDisplay()
						.getWidth() <= 320
						&& getWindow().getWindowManager().getDefaultDisplay()
								.getOrientation() == Surface.ROTATION_0
						|| getWindow().getWindowManager().getDefaultDisplay()
								.getOrientation() == Surface.ROTATION_180)//
				{
					Toast.makeText(
							getApplicationContext(),
							getString(R.string.schermopiccolo_risoluzionegrande),
							Toast.LENGTH_LONG).show();
				}
				if (getWindow().getWindowManager().getDefaultDisplay()
						.getWidth() <= 480
						&& getWindow().getWindowManager().getDefaultDisplay()
								.getOrientation() == Surface.ROTATION_90
						|| getWindow().getWindowManager().getDefaultDisplay()
								.getOrientation() == Surface.ROTATION_270) {
					Toast.makeText(
							getApplicationContext(),
							getString(R.string.schermopiccolo_risoluzionegrande),
							Toast.LENGTH_LONG).show();
				}
			} else {
				if (getWindow().getWindowManager().getDefaultDisplay()
						.getWidth() > 320
						&& getWindow().getWindowManager().getDefaultDisplay()
								.getOrientation() == Surface.ROTATION_0
						|| getWindow().getWindowManager().getDefaultDisplay()
								.getOrientation() == Surface.ROTATION_180) {
					Toast.makeText(
							getApplicationContext(),
							getString(R.string.schermogrande_risoluzionepiccola),
							Toast.LENGTH_LONG).show();
				}
				if (getWindow().getWindowManager().getDefaultDisplay()
						.getWidth() > 480
						&& getWindow().getWindowManager().getDefaultDisplay()
								.getOrientation() == Surface.ROTATION_90
						|| getWindow().getWindowManager().getDefaultDisplay()
								.getOrientation() == Surface.ROTATION_270) {
					Toast.makeText(
							getApplicationContext(),
							getString(R.string.schermogrande_risoluzionepiccola),
							Toast.LENGTH_LONG).show();
				}
			}
		}

	}

	private void __chechScreenOrientation() {
		String default_resolution;
		if (android.os.Build.VERSION.SDK_INT < 11 
				|| android.os.Build.VERSION.SDK_INT >13 ){
				default_resolution = getResources().getString(R.string.portrait);
		}
		else{
			default_resolution = getResources().getString(R.string.landscape);
		}
		if (shared_preference.getString(
				getString(R.string.key_screen_orientation), default_resolution).startsWith("Po")) {
			setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
		} else {
			setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
		}
	}

	@Override
	public void onBackPressed() {
		//super.onBackPressed();
		 if (VariabiliBooleane.esegui_test_completo){
			 showDialog(DIALOG_SICURO_USCIRE);
//		Intent intent = new Intent(getApplicationContext(), Dimostrazione.class);
//		startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);
		
//		finish();
		}
		 else{
			 Intent intent = new Intent(getApplicationContext(), FirstActivity.class);
			 startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);
			 finish();
		 }
	}
	
	@Override
    protected Dialog onCreateDialog(int id){
    	super.onCreateDialog(id);
    	Dialog dialog = null;
    	switch (id) {	
		case DIALOG_SICURO_USCIRE:
			AlertDialog.Builder aboutBuilder_dialog = new AlertDialog.Builder(this);
			aboutBuilder_dialog.setTitle(R.string.vuoi_terminare_test);	
			aboutBuilder_dialog.setIcon(R.drawable.ic_launcher);
			aboutBuilder_dialog.setCancelable(false);
			aboutBuilder_dialog.setPositiveButton(getString(R.string.si), new DialogInterface.OnClickListener() {				
				@Override
				public void onClick(DialogInterface dialog, int which) {
					Intent intent = new Intent(getApplicationContext(), Dimostrazione.class);
					startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);	
				}
			});
			aboutBuilder_dialog.setNegativeButton("No", new DialogInterface.OnClickListener() {				
				@Override
				public void onClick(DialogInterface dialog, int which) {
				}
			});
			dialog = aboutBuilder_dialog.create();
			break;				
		default:
			break;
		}
    	return dialog;
    }
	
	@Override
	public boolean onKeyDown(int keyCode, KeyEvent event) {
				
		return super.onKeyDown(keyCode, event);
	}
	
	

	@Override
	public void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		shared_preference = PreferenceManager.getDefaultSharedPreferences(this);
		shared_preference.registerOnSharedPreferenceChangeListener(this);

//		if (android.os.Build.VERSION.SDK_INT<11){
		__chechScreenOrientation();
//		}
		
		requestWindowFeature(Window.FEATURE_NO_TITLE);
		getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
				WindowManager.LayoutParams.FLAG_FULLSCREEN);		

		if (android.os.Build.VERSION.SDK_INT<11){
		__checkScreenResolution();
		}
		else{
			if (VariabiliBooleane.prova_A_finita) {
				setContentView(R.layout.main_b_grande);
			} else {
				setContentView(R.layout.main_schermo_grande);
			}
		}

		__init__();
		
		this.setVolumeControlStream(AudioManager.STREAM_MUSIC);

		if (android.os.Build.VERSION.SDK_INT<11){
		__chek_and_Toast();
		}
		
		  if (lineaAmano){
				bottoni [0] = button1;
				bottoni [1] = button2;
				bottoni [2] = button3;
				bottoni [3] = button4;
				bottoni [4] = button5;
				bottoni [5] = button6;
				bottoni [6] = button7;
				bottoni [7] = button8;				
				bottoni [8] = button9;
				bottoni [9] = button10;
				bottoni [10] = button11;
				bottoni [11] = button12;
				bottoni [12] = button13;
				bottoni [13] = button14;
				bottoni [14] = button15;
				bottoni [15] = button16;
				bottoni [16] = button17;
				bottoni [17] = button18;
				bottoni [18] = button19;
				bottoni [19] = button20;
				bottoni [20] = button21;
				bottoni [21] = button22;
				bottoni [22] = button23;
				bottoni [23] = button24;
				bottoni [24] = button25;
				relative_layout.addView(new MyView(getApplicationContext(), bottoni[count]));
			}

		if(!lineaAmano){
		button1.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (!linee_tracciate[1] && !errore) {
					startX = button1.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button1.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button1.setBackgroundDrawable(getResources() .getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					linee_tracciate[1] = true;


					if (!VariabiliBooleane.prova_A_finita) {
						chrono_A.start();
					} else {
						chrono_B.start();
					}
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button1.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button1.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button1.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button1.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button2.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[1] && !linee_tracciate[2] && !errore) {
					stopX = button2.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button2.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button2.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button2.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button2.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[2] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button2.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button2.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);							
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button2.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button2.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button3.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[2] && !linee_tracciate[3] && !errore) {
					stopX = button3.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button3.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button3.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button3.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button3.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[3] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button3.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button3.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button3.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button3.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button4.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[3] && !linee_tracciate[4] && !errore) {
					stopX = button4.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button4.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button4.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button4.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button4.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[4] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button4.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button4.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button4.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button4.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button5.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[4] && !linee_tracciate[5] && !errore) {
					stopX = button5.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button5.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button5.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button5.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button5.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[5] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button5.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button5.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button5.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button5.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button6.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[5] && !linee_tracciate[6] && !errore) {
					stopX = button6.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button6.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button6.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button6.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button6.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[6] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button6.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button6.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button6.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button6.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button7.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[6] && !linee_tracciate[7] && !errore) {
					stopX = button7.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button7.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button7.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button7.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button7.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[7] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button7.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button7.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button7.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button7.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button8.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[7] && !linee_tracciate[8] && !errore) {
					stopX = button8.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button8.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button8.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button8.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button8.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[8] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button8.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button8.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button8.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button8.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button9.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[8] && !linee_tracciate[9] && !errore) {
					stopX = button9.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button9.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button9.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button9.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button9.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[9] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button9.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button9.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button9.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button9.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button10.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[9] && !linee_tracciate[10] && !errore) {
					stopX = button10.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button10.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button10.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button10.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button10.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[10] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button10.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button10.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button10.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button10.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button11.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[10] && !linee_tracciate[11] && !errore) {
					stopX = button11.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button11.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button11.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button11.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button11.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[11] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button11.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button11.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button11.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button11.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button12.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[11] && !linee_tracciate[12] && !errore) {
					stopX = button12.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button12.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button12.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button12.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button12.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[12] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button12.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button12.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button12.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button12.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button13.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[12] && !linee_tracciate[13] && !errore) {
					stopX = button13.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button13.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button13.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button13.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button13.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[13] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button13.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button13.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button13.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button13.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button14.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[13] && !linee_tracciate[14] && !errore) {
					stopX = button14.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button14.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button14.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button14.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button14.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[14] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button14.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button14.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button14.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button14.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button15.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[14] && !linee_tracciate[15] && !errore) {
					stopX = button15.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button15.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button15.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button15.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button15.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[15] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button15.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button15.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button15.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button15.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button16.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[15] && !linee_tracciate[16] && !errore) {
					stopX = button16.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button16.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button16.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button16.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button16.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[16] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button16.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button16.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button16.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button16.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button17.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[16] && !linee_tracciate[17] && !errore) {
					stopX = button17.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button17.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button17.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button17.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button17.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[17] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button17.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button17.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button17.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button17.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button18.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[17] && !linee_tracciate[18] && !errore) {
					stopX = button18.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button18.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button18.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button18.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button18.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[18] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button18.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button18.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button18.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button18.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button19.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[18] && !linee_tracciate[19] && !errore) {
					stopX = button19.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button19.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button19.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button19.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button19.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[19] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button19.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button19.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button19.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button19.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button20.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[19] && !linee_tracciate[20] && !errore) {
					stopX = button20.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button20.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button20.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button20.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button20.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[20] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button20.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button20.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button20.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button20.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button21.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[20] && !linee_tracciate[21] && !errore) {
					stopX = button21.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button21.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button21.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button21.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button21.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[21] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button21.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button21.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button21.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button21.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button22.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[21] && !linee_tracciate[22] && !errore) {
					stopX = button22.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button22.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button22.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button22.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button22.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[22] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button22.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button22.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button22.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button22.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button23.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[22] && !linee_tracciate[23] && !errore) {
					stopX = button23.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button23.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button23.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button23.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button23.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[23] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button23.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button23.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button23.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button23.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button24.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[23] && !linee_tracciate[24] && !errore) {
					stopX = button24.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button24.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button24.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button24.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button24.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[24] = true;
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button24.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button24.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button24.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button24.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		button25.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[24] && !linee_tracciate[25] && !errore) {
					stopX = button25.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					stopY = button25.getTop() + RAGGIO - Linea.SPESS_LINEA;
					if (tieni_traccia) {
						button25.setBackgroundDrawable(getResources()
								.getDrawable(R.drawable.cerchio_verde_drawable));
					}
					if (suono_corretto) {
						correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
					}
					relative_layout.addView(new Linea(getApplicationContext(),
							startX, startY, stopX, stopY));
					startX = button25.getLeft() + RAGGIO - Linea.SPESS_LINEA;
					startY = button25.getTop() + RAGGIO - Linea.SPESS_LINEA;
					linee_tracciate[25] = true;
					if(VariabiliBooleane.esegui_test_completo){
					Intent intent = new Intent(getApplicationContext(), Spiega.class);
					startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);
//					VariabiliBooleane.esegui_test_completo = true;
					}
					if (!VariabiliBooleane.prova_A_finita) {
						VariabiliBooleane.prova_A_finita = true;
						chrono_A.stop();
						chrono_A_text = chrono_A.getText().toString();
						nome_partecipante = FirstActivity.nome_partecipante;
					} else {
						VariabiliBooleane.prova_B_finita = true;
						chrono_B.stop();
						chrono_B_text = chrono_B.getText().toString();
//						try {
//							fos_nome = openFileOutput(NAME, Context.MODE_PRIVATE);
//							fos_tempo_A = openFileOutput(TEMPO_A, Context.MODE_PRIVATE);
//							fos_tempo_B = openFileOutput(TEMPO_B, Context.MODE_PRIVATE);
////							String nome_part = intent.getStringExtra(FirstActivity.KEY_NOME_PARTECIPANTE);
//							fos_nome.write(FirstActivity.nome_partecipante.getBytes());
//							fos_tempo_A.write(chrono_A_text.getBytes());
//							fos_tempo_B.write(chrono_B_text.getBytes());
//							fos_nome.close();
//							fos_tempo_A.close();
//							fos_tempo_B.close();
//						} catch (FileNotFoundException e) {
//							// TODO Auto-generated catch block
//							e.printStackTrace();
//						} catch (IOException e) {
//							// TODO Auto-generated catch block
//							e.printStackTrace();
//						}
					}
				} else {
					if (startXRosso != 0) {
						errore = true;
						stopXRosso = button25.getLeft() + RAGGIO
								- Linea.SPESS_LINEA;
						stopYRosso = button25.getTop() + RAGGIO
								- Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione) {
							vibrator.vibrate(50);
						}
						if (suono_errore) {
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);
					}
				}
				startXRosso = button25.getLeft() + RAGGIO - Linea.SPESS_LINEA;
				startYRosso = button25.getTop() + RAGGIO - Linea.SPESS_LINEA;
			}
		});
		relative_layout.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				errore = false;
				relative_layout.removeView(LR);
				linee_rosse.clear();
				startXRosso = 0;
			}
		});
		}//fine if LineaMano
	}

	@Override
	protected void onPause() {
		super.onPause();
		SharedPreferences prefs = getSharedPreferences(PREFS_KEY,
				Context.MODE_PRIVATE);
		SharedPreferences.Editor editor = prefs.edit();
		editor.putString(KEY_CHRONO_A, chrono_A_text);
		editor.putString(KEY_CHRONO_B, chrono_B_text);
		editor.putString(KEY_NOME_PARTECIPANTE, FirstActivity.nome_partecipante);
		editor.commit();

		errore = false;
		linee_rosse.clear();
		startXRosso = 0;
		
		count = 1;
	}

	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
		super.onActivityResult(requestCode, resultCode, data);
		finish();
	}

	@Override
	public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
		// if (key.equalsIgnoreCase(getString(R.string.key_resolution))){
		// if (prefs.getString(getString(R.string.key_resolution),
		// "").contains("800")){
		// schermo_grande = true;
		// }
		// else{
		// schermo_grande = false;
		// }
		// }
	}

	// ==========CLASSI
	// INTERNE==================================================
	
	public class MyView extends View {
		private Paint mPaint;
//		private Bitmap mBitmap;
		private Canvas mCanvas;
		private Path mPath;
		private float mX, mY;
		private static final float TOUCH_TOLERANCE = 4;
		Button [] buttoni;
		Button bottone;
		boolean discoCentrato = false;
//		int count =1;

		public MyView(Context c) {
			super(c);
			__init__();
		}
		public MyView(Context c, Button b) {
			super(c);
			__init__();
			bottone = b;
		}
//		public MyView(Context c, Button [] b) {
//			super(c);
//			__init__();
//			buttoni = b;
//		}
		private void __init__(){
//			mBitmap = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888);
//			mCanvas = new Canvas(mBitmap);
			mCanvas = new Canvas();
			mPath = new Path();
			mPaint = new Paint();
			mPaint.setAntiAlias(true);
			mPaint.setDither(true);
			mPaint.setColor(Color.rgb(37, 78, 104));
			mPaint.setStyle(Paint.Style.STROKE);
			mPaint.setStrokeJoin(Paint.Join.ROUND);
			mPaint.setStrokeCap(Paint.Cap.ROUND);
			mPaint.setStrokeWidth(4);
		}
//		@Override
//		protected void onSizeChanged(int w, int h, int oldw, int oldh) {
//			super.onSizeChanged(w, h, oldw, oldh);
//		}
		public void colorChanged(int color) {
			mPaint.setColor(color);
		}
		@Override
		protected void onDraw(Canvas canvas) {
			canvas.drawPath(mPath, mPaint);
		}	
		private void touch_start(float x, float y) {
//			mPath.reset();			
			if (!VariabiliBooleane.prova_A_finita) {
				chrono_A.start();
				
			} else {
				chrono_B.start();
			}
			mPath.moveTo(x, y);
			mX = x;
			mY = y;
		}
		private void touch_move(float x, float y) {
			float dx = Math.abs(x - mX);
			float dy = Math.abs(y - mY);
			if (dx >= TOUCH_TOLERANCE || dy >= TOUCH_TOLERANCE) {
				mPath.quadTo(mX, mY, (x + mX) / 2, (y + mY) / 2);
				mX = x;
				mY = y;
			}
		}

		private void touch_up(Button b) {
			mPath.lineTo(mX, mY);
			// commit the path to our offscreen
			mCanvas.drawPath(mPath, mPaint);
			// kill this so we don't double draw
//			mPath.reset();
			if (mX < b.getRight()&&mX>b.getLeft()&&mY>b.getTop()&&mY<b.getBottom()){
				if(suono_corretto){
					correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
				}
				if (tieni_traccia){
					button1.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
					 b.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
				}
				mPaint.setColor(Color.GREEN);				
				invalidate();
				mCanvas.drawPath(mPath, mPaint);
				if(TrailMakingTestActivity.count < TrailMakingTestActivity.bottoni.length-1){				
					TrailMakingTestActivity.count ++;
					my_view = new MyView(getApplicationContext(), TrailMakingTestActivity.bottoni[count]);
					relative_layout.addView(my_view);		
				}
				else{							
					if (VariabiliBooleane.esegui_test_completo){
					Intent intent = new Intent(getApplicationContext(), Spiega.class);
					startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);
//					VariabiliBooleane.esegui_test_completo = false;
					}
					if (!VariabiliBooleane.prova_A_finita) {
						VariabiliBooleane.prova_A_finita = true;
						chrono_A.stop();
						chrono_A_text = chrono_A.getText().toString();
						nome_partecipante = FirstActivity.nome_partecipante;
					} else {
						VariabiliBooleane.prova_B_finita = true;
						chrono_B.stop();
						chrono_B_text = chrono_B.getText().toString();
//						try {
//							fos_nome = openFileOutput(NAME, Context.MODE_PRIVATE);
//							fos_tempo_A = openFileOutput(TEMPO_A, Context.MODE_PRIVATE);
//							fos_tempo_B = openFileOutput(TEMPO_B, Context.MODE_PRIVATE);
//							fos_nome.write(FirstActivity.nome_partecipante.getBytes());
//							fos_tempo_A.write(chrono_A_text.getBytes());
//							fos_tempo_B.write(chrono_B_text.getBytes());
//							fos_nome.close();
//							fos_tempo_A.close();
//							fos_tempo_B.close();
//						} catch (FileNotFoundException e) {
//							// TODO Auto-generated catch block
//							e.printStackTrace();
//						} catch (IOException e) {
//							// TODO Auto-generated catch block
//							e.printStackTrace();
//						}					
					}
				}
			}
			else{
				if (vibrazione){
					vibrator.vibrate(50);
				}
				if (suono_errore){	
					error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);										
				}
				mPaint.setColor(Color.RED);
				invalidate();
				mCanvas.drawPath(mPath, mPaint);
			}
		}
		
		private boolean sulBottone(Button b, float x, float y){
			return x < b.getRight()&&x>b.getLeft()&&y>b.getTop()&&y<b.getBottom();
		}

		@Override
		public boolean onTouchEvent(MotionEvent event) {
		
			float x = event.getX();
			float y = event.getY();
			boolean toccato = false;
			switch (event.getAction()) {				
			case MotionEvent.ACTION_DOWN:
				if (sulBottone(TrailMakingTestActivity.bottoni[count-1], x, y)){
				mPaint.setColor(Color.rgb(37, 78, 104));
				touch_start(x, y);
				invalidate();
				toccato = true;
				}
				else{
					toccato = false;					
					if (mPaint.getColor()==Color.RED){
						relative_layout.removeViewAt(relative_layout.getChildCount()-1);
//						relative_layout.removeView(my_view);
						relative_layout.addView(new MyView(getApplicationContext(), 
								TrailMakingTestActivity.bottoni[count]));							
					}
				}				
				//qui c'erano ;
				break;
			case MotionEvent.ACTION_MOVE:
				touch_move(x, y);
				invalidate();					
				break;
			case MotionEvent.ACTION_UP:					
//				Button button = buttoni [count];
					touch_up(bottone);					
				// invalidate();					
				break;
			}			
			
			return toccato;
		}
			
	}
	
	
	public class Linea extends View {
		int startX, startY, stopX, stopY;
		Paint verde;
		static final int SPESS_LINEA = 4;

		public void __init__() {
			verde = new Paint();
			verde.setAntiAlias(true);
			verde.setStrokeWidth(SPESS_LINEA);
			verde.setColor(Color.GREEN);
		}

		public Linea(Context context) {
			super(context);
			__init__();
		}

		public Linea(Context context, int startX, int startY, int stopX,
				int stopY) {
			super(context);
			__init__();
			this.startX = startX;
			this.startY = startY;
			this.stopX = stopX;
			this.stopY = stopY;
		}

		@Override
		protected void onDraw(Canvas canvas) {
			super.onDraw(canvas);
			canvas.drawLine(startX, startY, stopX, stopY, verde);
		}
	}

	public class LineaRossa extends View {
		int startX, startY, stopX, stopY;
		Paint rosso;
		ArrayList<Integer> mLinea;

		public void __init__() {
			rosso = new Paint();
			rosso.setAntiAlias(true);
			rosso.setStrokeWidth(Linea.SPESS_LINEA);
			rosso.setColor(Color.RED);
		}

		public LineaRossa(Context context) {
			super(context);
			__init__();
		}

		public LineaRossa(Context context, int startX, int startY, int stopX,
				int stopY) {
			super(context);
			__init__();
			this.startX = startX;
			this.startY = startY;
			this.stopX = stopX;
			this.stopY = stopY;
		}

		@Override
		protected void onDraw(Canvas canvas) {
			super.onDraw(canvas);
			// canvas.drawLine(startX, startY, stopX, stopY, rosso);
			canvas.drawLines(__disegna_linee(), rosso);
		}

		private float[] __disegna_linee() {
			float[] linea = new float[mLinea.size()];
			for (int i = 0; i < mLinea.size(); i++) {
				linea[i] = mLinea.get(i);
			}
			invalidate();
			return linea;
		}

		public void setLinea(ArrayList<Integer> l) {
			this.mLinea = l;
		}
	}

	public static class VariabiliBooleane {
		static boolean prova_A_finita;
		static boolean prova_B_finita;
		static boolean esegui_test_completo;
	}

//	public class Bottone extends Button {
//
//		public Bottone(Context context) {
//			super(context);
//			// setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_drawable));
//		}
//
//		@Override
//		protected void onDraw(Canvas canvas) {
//			super.onDraw(canvas);
//			setBackgroundDrawable(getResources().getDrawable(
//					R.drawable.cerchio_drawable));
//		}
//
//	}

//	public class Cerchio extends View {
//		static final int RAGGIO_PICCOLO = 20;
//		static final int RAGGIO_GRANDE = 22;
//		int x;
//		int y;
//		String text;
//		Paint nero;
//		Paint bianco;
//
//		private void __init__() {
//			nero = new Paint();
//			nero.setAntiAlias(true);
//			nero.setColor(Color.BLACK);
//			bianco = new Paint();
//			bianco.setAntiAlias(true);
//			bianco.setColor(Color.WHITE);
//		}
//
//		public Cerchio(Context context) {
//			super(context);
//			__init__();
//		}
//
//		public Cerchio(Context context, int x, int y, String t) {
//			super(context);
//			__init__();
//			this.x = x;
//			this.y = y;
//			this.text = t;
//		}
//
//		@Override
//		protected void onDraw(Canvas canvas) {
//			super.onDraw(canvas);
//			canvas.drawCircle(x, y, RAGGIO_GRANDE, bianco);
//			canvas.drawCircle(x, y, RAGGIO_PICCOLO, nero);
//			if (text.length() == 1) {
//				canvas.drawText(text, x - 3, y + 3, bianco);
//			} else {
//				canvas.drawText(text, x - 6, y + 3, bianco);
//			}
//
//		}
//
//	}

}