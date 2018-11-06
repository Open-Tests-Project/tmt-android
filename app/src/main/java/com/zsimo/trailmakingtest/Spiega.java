package com.zsimo.trailmakingtest;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.zsimo.trailmakingtest.TrailMakingTestActivity.VariabiliBooleane;

public class Spiega extends Activity {
	static TextView text_view_spiega;
	static TextView text_view_spiega_titolo;	
	LinearLayout sfondo;
	ScrollView scroll_view;
	static boolean portait;
	public static int orientamento;
//	static final int DIALOG_RISULTATI = 0;
	
	public static void __setTextSpiega (String s){
		text_view_spiega.setText(s);
	}
	public static void __setTextSpiegaTitolo (String s){
		text_view_spiega_titolo.setText(s);
	}
	
	@Override
	public void onBackPressed() {
		super.onBackPressed();
		if (!VariabiliBooleane.prova_A_finita){	
			Intent intent = new Intent(getApplicationContext(), FirstActivity.class);
			startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);
		}		
	}
	
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
//		requestWindowFeature(android.R.style.Theme_Black_NoTitleBar_Fullscreen);		
//		  requestWindowFeature(Window.FEATURE_NO_TITLE);		 
//			getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, 
//					WindowManager.LayoutParams.FLAG_FULLSCREEN);	
//			setTheme(android.R.style.Theme_Black_NoTitleBar_Fullscreen);
		setContentView(R.layout.spiega);		
		
//		Settings.faNulla();
		
		sfondo = (LinearLayout)findViewById(R.id.linearLayout1);
		scroll_view = (ScrollView)findViewById(R.id.scroll_view);
		text_view_spiega = (TextView)findViewById(R.id.text_view_spiega);
		text_view_spiega_titolo = (TextView)findViewById(R.id.text_view_spiega_titolo);
		if (VariabiliBooleane.prova_A_finita&&!VariabiliBooleane.prova_B_finita){
			__setTextSpiegaTitolo(getString(R.string.parte_B));
			__setTextSpiega(getString(R.string.spiega_B));			
			
		}
		else if(VariabiliBooleane.prova_B_finita){
			__setTextSpiegaTitolo(getString(R.string.prova_terminata));
			__setTextSpiega(getString(R.string.prova_terminata_grazie));	
		}
		else{
		__setTextSpiegaTitolo(getString(R.string.parte_A));
		__setTextSpiega(getString(R.string.spiega_A));
		}
		
		scroll_view.setOnTouchListener(new View.OnTouchListener() {			
			@Override
			public boolean onTouch(View arg0, MotionEvent event) {
				if(!VariabiliBooleane.prova_B_finita&& event.getAction() == MotionEvent.ACTION_DOWN){
//					Toast.makeText(getApplicationContext(), ""+getWindow().getWindowManager().getDefaultDisplay().getOrientation(), Toast.LENGTH_LONG).show();
//					if (getWindow().getWindowManager().getDefaultDisplay().getOrientation() == Surface.ROTATION_0 
//							|| getWindow().getWindowManager().getDefaultDisplay().getOrientation() == Surface.ROTATION_180){
//						portait = true;
//					}
//					else{
//						portait = false;
//					}
					if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.FROYO) {
						orientamento = getWindow().getWindowManager().getDefaultDisplay().getRotation();
					}
					else{
						orientamento = getWindow().getWindowManager().getDefaultDisplay().getOrientation();
					}
					orientamento = getWindow().getWindowManager().getDefaultDisplay().getOrientation();
					Intent intent = new Intent(getApplicationContext(), Dimostrazione.class);
					startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);					
					}
				return true;
			}
		});
//		sfondo.setOnClickListener(new View.OnClickListener() {			
//			@Override
//			public void onClick(View arg0) {
//				if(!VariabiliBooleane.prova_B_finita){
//				Intent intent = new Intent(getApplicationContext(), Dimostrazione.class);
//				startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);
//				}
//			}
//		});
	}
	
	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
		super.onActivityResult(requestCode, resultCode, data);
		System.out.println("onactivityResult spiega");
		finish();
	}
	
	@Override
	public boolean onCreateOptionsMenu(Menu menu) {
		super.onCreateOptionsMenu(menu);
		if (VariabiliBooleane.prova_B_finita){
		MenuInflater menu_inflater = getMenuInflater();
		menu_inflater.inflate(R.menu.menu_risultati, menu);
		}
		return true;
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		switch (item.getItemId()) {
		case R.id.risultati:
//			 showDialog(DIALOG_RISULTATI);
//			Dialog d = new Dialog(getApplicationContext());
//			d.setTitle(R.string.risultati);
//			TextView tv = new TextView(getApplicationContext());
//			tv.setText("tempo prima prova:   ");
//			d.setContentView(tv);
//			d.show();
			Intent intent = new Intent(getApplicationContext(), Risultati.class);
			startActivityForResult(intent, FirstActivity.REQUEST_FOR_RESULT);
			return true;

		default:
			return super.onOptionsItemSelected(item);
		}
	}
	
//	@Override
//    protected Dialog onCreateDialog(int id)  {
//    	super.onCreateDialog(id);
//    	Dialog dialog = null;
//    	switch (id) {			
////		case DIALOG_RISULTATI:
////			AlertDialog.Builder aboutBuilder_help = new AlertDialog.Builder(this);
////			aboutBuilder_help.setTitle(R.string.risultati);	
////			aboutBuilder_help.setMessage("risultato prova A:.....");
////			aboutBuilder_help.setCancelable(true);
//			Dialog customDialog = new Dialog(this);
////			TextView tv = (TextView)customDialog.findViewById(R.id.risultato_nome);
//////			tv.setText(FirstActivity.nome_partecipante+" "/*+ TrailMakingTestActivity.chrono_A.getText().toString()*/);
//			customDialog.setContentView(R.layout.risultati);
//			customDialog.setTitle(R.string.risultati);
//			dialog = customDialog;
//			break;			
//						
//		default:
//			break;
//		}
//    	return dialog;
//    }

	
}
