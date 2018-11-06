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
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.Vibrator;
import android.preference.PreferenceManager;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.RelativeLayout;
import android.widget.Toast;

import com.zsimo.trailmakingtest.TrailMakingTestActivity.VariabiliBooleane;

public class Dimostrazione extends Activity implements OnSharedPreferenceChangeListener {
	static final int RAGGIO = 25;
	static final float VOL_ERROR =  AudioManager.STREAM_MUSIC;
	static final float VOL_CORRECT = (float) (AudioManager.STREAM_MUSIC-0.2);
	static RelativeLayout relative_layout;
	Button button1, button2, button3 ,button4, button5, button6, button7, button8, inizio_parte_a;
	static int startX, startY, stopX, stopY, startXRosso, startYRosso, stopXRosso, stopYRosso;
	static boolean [] linee_tracciate = new boolean [9];
	static ArrayList<Integer> linee_rosse = new ArrayList<Integer>();
	LineaRossa LR;
	static boolean vibrazione, suono_errore, suono_corretto, schermo_grande, errore, tieni_traccia, lineaAmano;
	SharedPreferences shared_preference; 
	SoundPool error, correct;
	int error_sound, correct_sound;
	Vibrator vibrator;
	static int count = 1;
	static Button [] bottoni = new Button [8];
	static final int DIALOG_SICURO_USCIRE = 27;
//	public static boolean finish;

	private void __init__(){
		relative_layout = (RelativeLayout)findViewById(R.id.relative_layout);      
        button1 = (Button)findViewById(R.id.button1);
        button2 = (Button)findViewById(R.id.button2);
        button3 = (Button)findViewById(R.id.button3);
        button4 = (Button)findViewById(R.id.button4);
        button5 = (Button)findViewById(R.id.button5);
        button6 = (Button)findViewById(R.id.button6);
        button7 = (Button)findViewById(R.id.button7);
        button8 = (Button)findViewById(R.id.button8);
        inizio_parte_a = (Button)findViewById(R.id.button_start_partA);   
        for (int i =0; i<linee_tracciate.length; i++){
        	linee_tracciate[i] = false;
        }
       vibrazione = shared_preference.getBoolean(getString(R.string.key_vibration), false);
       suono_errore = shared_preference.getBoolean(getString(R.string.key_suono_errore), false);
       suono_corretto = shared_preference.getBoolean(getString(R.string.key_suono_corretto), false);          
       tieni_traccia = shared_preference.getBoolean(getString(R.string.key_tieni_traccia), false);
       lineaAmano = shared_preference.getBoolean(getString(R.string.key_linea_mano), false);
       if (VariabiliBooleane.prova_A_finita){			
			inizio_parte_a.setText(R.string.inizio_prova_b);
		}
       error = new SoundPool(5, AudioManager.STREAM_MUSIC, 0);
       error_sound = error.load(this, R.raw.errore, 1);
       correct = new SoundPool(5, AudioManager.STREAM_MUSIC, 0);
       correct_sound = correct.load(this, R.raw.correct, 1);       
       vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE); 
       
	}
	
	private void __checkScreenResolution(){//in questo caso controlla se sei alla prima o seconda prova
		if (VariabiliBooleane.prova_A_finita){
			setContentView(R.layout.dimostrazione_b);
		}
		else{
			setContentView(R.layout.dimostrazione_a);
		}			    
	}

	
	private void __chechScreenOrientation(){

	}
	
	@Override
	protected void onRestart() {
		super.onRestart();
//		finishActivity(FirstActivity.REQUEST_FOR_RESULT);
	}
	
	@Override
	public void onBackPressed() {
		//super.onBackPressed();
		if (VariabiliBooleane.esegui_test_completo){
		showDialog(DIALOG_SICURO_USCIRE);
//		Intent intent = new Intent(getApplicationContext(), Spiega.class);
//		startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);	
		
//		finish();
		}
		else{
			Intent intent = new Intent(getApplicationContext(), FirstActivity.class);
//			setResult(RESULT_EXIT, intent);		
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
					Intent intent = new Intent(getApplicationContext(), Spiega.class);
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
	
//	@Override
//	protected void onResume() {
//		super.onResume();
//		  if (finish){
//			  finish = false;
//          	finish();
//          }
//	}
	
	
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);           
        shared_preference = PreferenceManager.getDefaultSharedPreferences(this);		
        shared_preference.registerOnSharedPreferenceChangeListener(this);                      
        
        if (FirstActivity.finish){//senza di questo, quando uscivo dalla FirstActivity mi riappariva questa activity (Dimostrazione)
        	finish();				//hardcoding ma funge
        }        
        if(VariabiliBooleane.prova_A_finita){
        	setTitle(R.string.dimostrazione_b);
        }
        else{
        	setTitle(R.string.dimostrazione_a);
        }
        
//        if (android.os.Build.VERSION.SDK_INT<11){
        
//		__chechScreenOrientation();
        
//        }		
		
		getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
		getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN);	
	    
//		if (android.os.Build.VERSION.SDK_INT<11){
		__checkScreenResolution();
//		}
		
        __init__();                  
        
    	this.setVolumeControlStream(AudioManager.STREAM_MUSIC);
        
        if (lineaAmano){
			bottoni [0] = button1;
			bottoni [1] = button2;
			bottoni [2] = button3;
			bottoni [3] = button4;
			bottoni [4] = button5;
			bottoni [5] = button6;
			bottoni [6] = button7;
			bottoni [7] = button8;
			relative_layout.addView(new MyView(getApplicationContext(), bottoni[count]));
		}
                  
        if(!lineaAmano){
        button1.setOnClickListener(new View.OnClickListener() {        	
			@Override
			public void onClick(View view) {							
				if (!linee_tracciate[1]&&!errore){
				startX = button1.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startY = button1.getTop()+RAGGIO-Linea.SPESS_LINEA;
				if (tieni_traccia){
				 button1.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
				}
				if(suono_corretto){
					correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
				}
				linee_tracciate [1] = true;
				}
				else{
					if (startXRosso!=0){
						errore = true;
						stopXRosso = button1.getLeft()+RAGGIO-Linea.SPESS_LINEA;
						stopYRosso = button1.getTop()+RAGGIO-Linea.SPESS_LINEA;					
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione){
							vibrator.vibrate(50);
						}
						if (suono_errore){
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);	
						}
						LR = new LineaRossa(getApplicationContext());
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);			
				}
				}
				startXRosso = button1.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startYRosso = button1.getTop()+RAGGIO-Linea.SPESS_LINEA;
			}
		});
        button2.setOnClickListener(new View.OnClickListener() {        	
			@Override
			public void onClick(View arg0) {		
				if (linee_tracciate[1]&&!linee_tracciate[2]&&!errore){
				stopX = button2.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				stopY = button2.getTop()+RAGGIO-Linea.SPESS_LINEA;
				if (tieni_traccia){
					 button2.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
					}
				if(suono_corretto){
					correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
				}
				relative_layout.addView(new Linea(getApplicationContext(), startX, startY, stopX, stopY));		
				startX = button2.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startY = button2.getTop()+RAGGIO-Linea.SPESS_LINEA;
				linee_tracciate[2] =true;
				}
				else{
					if (startXRosso!=0){
						errore = true;
					stopXRosso = button2.getLeft()+RAGGIO-Linea.SPESS_LINEA;
					stopYRosso = button2.getTop()+RAGGIO-Linea.SPESS_LINEA;					
					linee_rosse.add(startXRosso);
					linee_rosse.add(startYRosso);
					linee_rosse.add(stopXRosso);
					linee_rosse.add(stopYRosso);
					if (vibrazione){
						vibrator.vibrate(50);
					}
					if (suono_errore){	
						error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);										
					}
					LR = new LineaRossa(getApplicationContext());
					LR.setLinea(linee_rosse);
					relative_layout.addView(LR);	
				}
				}
				startXRosso = button2.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startYRosso = button2.getTop()+RAGGIO-Linea.SPESS_LINEA;
			}
		});
        button3.setOnClickListener(new View.OnClickListener() {        	
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[2]&&!linee_tracciate[3]&&!errore){
				stopX = button3.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				stopY = button3.getTop()+RAGGIO-Linea.SPESS_LINEA;
				if (tieni_traccia){
					 button3.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
					}
				if(suono_corretto){
					correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
				}
				relative_layout.addView(new Linea(getApplicationContext(), startX, startY, stopX, stopY));
				startX = button3.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startY = button3.getTop()+RAGGIO-Linea.SPESS_LINEA;
				linee_tracciate[3]=true;
				}
				else{
					if (startXRosso!=0){
						errore = true;
					stopXRosso = button3.getLeft()+RAGGIO-Linea.SPESS_LINEA;
					stopYRosso = button3.getTop()+RAGGIO-Linea.SPESS_LINEA;
					linee_rosse.add(startXRosso);
					linee_rosse.add(startYRosso);
					linee_rosse.add(stopXRosso);
					linee_rosse.add(stopYRosso);		
					if (vibrazione){
						vibrator.vibrate(50);
					}
					if (suono_errore){
						error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);
					}
					LR = new LineaRossa(getApplicationContext());			
					LR.setLinea(linee_rosse);
					relative_layout.addView(LR);				
				}
				}
				startXRosso = button3.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startYRosso = button3.getTop()+RAGGIO-Linea.SPESS_LINEA;			
			}
		});
        button4.setOnClickListener(new View.OnClickListener() {        	
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[3]&&!linee_tracciate[4]&&!errore){
				stopX = button4.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				stopY = button4.getTop()+RAGGIO-Linea.SPESS_LINEA;
				if (tieni_traccia){
					 button4.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
					}
				if(suono_corretto){
					correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
				}
				relative_layout.addView(new Linea(getApplicationContext(), startX, startY, stopX, stopY));
				startX = button4.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startY = button4.getTop()+RAGGIO-Linea.SPESS_LINEA;
				linee_tracciate[4]=true;
				}
				else{
					if (startXRosso!=0){
						errore = true;
					stopXRosso = button4.getLeft()+RAGGIO-Linea.SPESS_LINEA;
					stopYRosso = button4.getTop()+RAGGIO-Linea.SPESS_LINEA;
					linee_rosse.add(startXRosso);
					linee_rosse.add(startYRosso);
					linee_rosse.add(stopXRosso);
					linee_rosse.add(stopYRosso);	
					if (vibrazione){
						vibrator.vibrate(50);
					}
					if (suono_errore){
						error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);
					}
					LR = new LineaRossa(getApplicationContext());		
					LR.setLinea(linee_rosse);
					relative_layout.addView(LR);		
				}
				}
				startXRosso = button4.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startYRosso = button4.getTop()+RAGGIO-Linea.SPESS_LINEA;
			}
		});
        button5.setOnClickListener(new View.OnClickListener() {        	
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[4]&&!linee_tracciate[5]&&!errore){
				stopX = button5.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				stopY = button5.getTop()+RAGGIO-Linea.SPESS_LINEA;
				if (tieni_traccia){
					 button5.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
					}
				if(suono_corretto){
					correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
				}
				relative_layout.addView(new Linea(getApplicationContext(), startX, startY, stopX, stopY));
				startX = button5.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startY = button5.getTop()+RAGGIO-Linea.SPESS_LINEA;
				linee_tracciate[5]=true;
				}
				else{
					if (startXRosso!=0){
						errore = true;
					stopXRosso = button5.getLeft()+RAGGIO-Linea.SPESS_LINEA;
					stopYRosso = button5.getTop()+RAGGIO-Linea.SPESS_LINEA;
					linee_rosse.add(startXRosso);
					linee_rosse.add(startYRosso);
					linee_rosse.add(stopXRosso);
					linee_rosse.add(stopYRosso);
					if (vibrazione){
						vibrator.vibrate(50);
					}
					if (suono_errore){
						error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);
					}
					LR = new LineaRossa(getApplicationContext());		
					LR.setLinea(linee_rosse);
					relative_layout.addView(LR);		
				}
				}
				startXRosso = button5.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startYRosso = button5.getTop()+RAGGIO-Linea.SPESS_LINEA;
			}
		});
        button6.setOnClickListener(new View.OnClickListener() {        	
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[5]&&!linee_tracciate[6]&&!errore){
				stopX = button6.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				stopY = button6.getTop()+RAGGIO-Linea.SPESS_LINEA;
				if (tieni_traccia){
					 button6.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
					}
				if(suono_corretto){
					correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
				}
				relative_layout.addView(new Linea(getApplicationContext(), startX, startY, stopX, stopY));
				startX = button6.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startY = button6.getTop()+RAGGIO-Linea.SPESS_LINEA;
				linee_tracciate[6]=true;				
				}
				else{
					if (startXRosso!=0){
						errore = true;
						stopXRosso = button6.getLeft()+RAGGIO-Linea.SPESS_LINEA;
						stopYRosso = button6.getTop()+RAGGIO-Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione){
							vibrator.vibrate(50);
						}
						if (suono_errore){
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);
						}
						LR = new LineaRossa(getApplicationContext());		
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);			
				}
				}
				startXRosso = button6.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startYRosso = button6.getTop()+RAGGIO-Linea.SPESS_LINEA;			
			}
		});
        button7.setOnClickListener(new View.OnClickListener() {        	
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[6]&&!linee_tracciate[7]&&!errore){
				stopX = button7.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				stopY = button7.getTop()+RAGGIO-Linea.SPESS_LINEA;
				if (tieni_traccia){
					 button7.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
					}
				if(suono_corretto){
					correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
				}
				relative_layout.addView(new Linea(getApplicationContext(), startX, startY, stopX, stopY));
				startX = button7.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startY = button7.getTop()+RAGGIO-Linea.SPESS_LINEA;
				linee_tracciate[7]=true;
				}
				else{
					if (startXRosso!=0){
						errore = true;
						stopXRosso = button7.getLeft()+RAGGIO-Linea.SPESS_LINEA;
						stopYRosso = button7.getTop()+RAGGIO-Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione){
							vibrator.vibrate(50);
						}
						if (suono_errore){
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);
						}
						LR = new LineaRossa(getApplicationContext());		
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);		
				}
				}
				startXRosso = button7.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startYRosso = button7.getTop()+RAGGIO-Linea.SPESS_LINEA;
			}
		});
        button8.setOnClickListener(new View.OnClickListener() {        	
			@Override
			public void onClick(View arg0) {
				if (linee_tracciate[7]&&!linee_tracciate[8]&&!errore){
				stopX = button8.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				stopY = button8.getTop()+RAGGIO-Linea.SPESS_LINEA;
				if (tieni_traccia){
					 button8.setBackgroundDrawable(getResources().getDrawable(R.drawable.cerchio_verde_drawable));
					}
				if(suono_corretto){
					correct.play(correct_sound, VOL_CORRECT, VOL_CORRECT, 0, 0, 1);
				}
				relative_layout.addView(new Linea(getApplicationContext(), startX, startY, stopX, stopY));
				startX = button8.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startY = button8.getTop()+RAGGIO-Linea.SPESS_LINEA;
				linee_tracciate[8]=true;
				}
				else{
					if (startXRosso!=0){
						errore = true;
						stopXRosso = button8.getLeft()+RAGGIO-Linea.SPESS_LINEA;
						stopYRosso = button8.getTop()+RAGGIO-Linea.SPESS_LINEA;
						linee_rosse.add(startXRosso);
						linee_rosse.add(startYRosso);
						linee_rosse.add(stopXRosso);
						linee_rosse.add(stopYRosso);
						if (vibrazione){
							vibrator.vibrate(50);
						}
						if (suono_errore){
							error.play(error_sound, VOL_ERROR, VOL_ERROR, 0, 0, 1);
						}
						LR = new LineaRossa(getApplicationContext());		
						LR.setLinea(linee_rosse);
						relative_layout.addView(LR);		
				}
				}
				startXRosso = button8.getLeft()+RAGGIO-Linea.SPESS_LINEA;
				startYRosso = button8.getTop()+RAGGIO-Linea.SPESS_LINEA;
			}
		});
        relative_layout.setOnClickListener(new View.OnClickListener() {			
			@Override
			public void onClick(View arg0) {			
				errore = false;
				relative_layout.removeView(LR);
				linee_rosse.clear();		
				startXRosso =0;				
			}
		});
        }//fine if lineaMano
        inizio_parte_a.setOnClickListener(new View.OnClickListener() {			
			@Override
			public void onClick(View arg0) {
				if (VariabiliBooleane.esegui_test_completo){
//					finish();
				Intent intent = new Intent(getApplicationContext(), TrailMakingTestActivity.class);
				startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);
//				finish();
				}
				else{
					Toast.makeText(getApplicationContext(), R.string.toast_prova_completa, Toast.LENGTH_LONG).show();
				}
			}
		});      

    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    	super.onActivityResult(requestCode, resultCode, data);    	    		    	
    	finish();
    }
        @Override
	public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
		
	}

		@Override
    	protected void onPause() {
    		super.onPause();
    		errore = false;
    		linee_rosse.clear();		
			startXRosso =0;

			count = 1;		
//			ho tolto questo perc se no quando giri lo schermo l'app si chiude
//			finish();
    	}		

//==========CLASSI INTERNE==================================================
		
		public class MyView extends View {
			private Paint mPaint;
//			private Bitmap mBitmap;
			private Canvas mCanvas;
			private Path mPath;
			private float mX, mY;
			private static final float TOUCH_TOLERANCE = 4;
			Button [] buttoni;
			Button bottone;
			boolean discoCentrato = false;
//			int count =1;

			public MyView(Context c) {
				super(c);
				__init__();
			}
			public MyView(Context c, Button b) {
				super(c);
				__init__();
				bottone = b;
			}
//			public MyView(Context c, Button [] b) {
//				super(c);
//				__init__();
//				buttoni = b;
//			}
			private void __init__(){
//				mBitmap = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888);
//				mCanvas = new Canvas(mBitmap);
				mCanvas = new Canvas();
				mPath = new Path();
				mPaint = new Paint();
				mPaint.setAntiAlias(true);
				mPaint.setDither(true);
				mPaint.setColor(Color.rgb(37, 78, 104));
				mPaint.setStyle(Paint.Style.STROKE);
				mPaint.setStrokeJoin(Paint.Join.ROUND);
				mPaint.setStrokeCap(Paint.Cap.ROUND);
				mPaint.setStrokeWidth(5);
			}
//			@Override
//			protected void onSizeChanged(int w, int h, int oldw, int oldh) {
//				super.onSizeChanged(w, h, oldw, oldh);
//			}
			public void colorChanged(int color) {
				mPaint.setColor(color);
			}
			@Override
			protected void onDraw(Canvas canvas) {
				canvas.drawPath(mPath, mPaint);
			}	
			private void touch_start(float x, float y) {
//				mPath.reset();			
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
//				mPath.reset();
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
					if(Dimostrazione.count < Dimostrazione.bottoni.length-1){						
						Dimostrazione.count ++;
						Dimostrazione.relative_layout.addView(new MyView(getApplicationContext(), Dimostrazione.bottoni[count]));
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
					if (sulBottone(Dimostrazione.bottoni[count-1], x, y)){
					mPaint.setColor(Color.rgb(37, 78, 104));
					touch_start(x, y);
					invalidate();
					toccato = true;
					}
					else{
						toccato = false;					
						if (mPaint.getColor()==Color.RED){
							relative_layout.removeViewAt(relative_layout.getChildCount()-1);
							Dimostrazione.relative_layout.addView(new MyView(getApplicationContext(), 
									Dimostrazione.bottoni[count]));							
						}
					}				
					break;
				case MotionEvent.ACTION_MOVE:
					touch_move(x, y);
					invalidate();					
					break;
				case MotionEvent.ACTION_UP:					
//					Button button = buttoni [count];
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
    	public void __init__(){
    		verde = new Paint();
    		verde.setAntiAlias(true);
    		verde.setStrokeWidth(SPESS_LINEA);
    		verde.setColor(Color.GREEN);
    	}
		public Linea(Context context) {
			super(context);
			__init__();
		}
		public Linea(Context context, int startX, int startY, int stopX, int stopY) {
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
    	Paint  rosso;
    	ArrayList<Integer> mLinea;    	
    	public void __init__(){
    		rosso = new Paint();
    		rosso.setAntiAlias(true);
    		rosso.setStrokeWidth(Linea.SPESS_LINEA);
    		rosso.setColor(Color.RED);
    	}
		public LineaRossa(Context context) {
			super(context);
			__init__();
		}
		public LineaRossa(Context context, int startX, int startY, int stopX, int stopY) {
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
//			canvas.drawLine(startX, startY, stopX, stopY, rosso);		
			canvas.drawLines(__disegna_linee(), rosso);
		}    			
		
		private float [] __disegna_linee (){
			float [] linea = new float [mLinea.size()];
			for (int i =0; i< mLinea.size(); i++){
				linea [i] = mLinea.get(i);
			}
			invalidate();
			return linea;
		}
		
		public void setLinea (ArrayList<Integer> l){
			this.mLinea = l;
		}
    }
        
	
}