package com.zsimo.trailmakingtest;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

public class Risultati extends Activity {
	TextView text_view, chrono_A, chrono_B;
	Button exit, home;
	static final int REQUEST_FOR_EXIT = 2;
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.risultati);
		
		home = (Button)findViewById(R.id.button_home);
		exit = (Button)findViewById(R.id.button_exit);
		text_view = (TextView)findViewById(R.id.risultato_nome);
		chrono_A = (TextView)findViewById(R.id.chrono_parte_a);
		chrono_B = (TextView)findViewById(R.id.chrono_parta_b);
		
//		String nome = "";
//		String tempo_A = "";
//		String tempo_B = "";
//		FileInputStream fis_nome = null;
//		FileInputStream fis_tempo_A = null;
//		FileInputStream fis_tempo_B = null;
//		try {
//			fis_nome = openFileInput(TrailMakingTestActivity.NAME);
//			fis_tempo_A = openFileInput(TrailMakingTestActivity.TEMPO_A);
//			fis_tempo_B = openFileInput(TrailMakingTestActivity.TEMPO_B);
//			byte [] data_nome = new byte [fis_nome.available()];
//			byte [] data_tempo_A = new byte [fis_tempo_A.available()];
//			byte [] data_tempo_B = new byte [fis_tempo_B.available()];
//			while (fis_nome.read(data_nome)!=-1){
//				nome = new String(data_nome);
//			}
//			while (fis_tempo_A.read(data_tempo_A)!=-1){
//				tempo_A = new String(data_tempo_A);
//			}
//			while (fis_tempo_B.read(data_tempo_B)!=-1){
//				tempo_B = new String(data_tempo_B);
//			}
//		} catch (FileNotFoundException e) {
//			// TODO Auto-generated catch block
//			e.printStackTrace();
//		} catch (IOException e) {
//			// TODO Auto-generated catch block
//			e.printStackTrace();
//		}finally{
//			try {
//				fis_nome.close();
//				fis_tempo_A.close();
//				fis_tempo_B.close();
//			} catch (IOException e) {
//				// TODO Auto-generated catch block
//				e.printStackTrace();
//			}
//		}			
		SharedPreferences prefs = getSharedPreferences(TrailMakingTestActivity.PREFS_KEY, Context.MODE_PRIVATE);
		String chrono_A_text = prefs.getString(TrailMakingTestActivity.KEY_CHRONO_A, "");
		String chrono_B_text = prefs.getString(TrailMakingTestActivity.KEY_CHRONO_B, "");
		String nome_partecipante = prefs.getString(TrailMakingTestActivity.KEY_NOME_PARTECIPANTE, "");
		text_view.setText(nome_partecipante);
		chrono_A.setText(chrono_A_text);
		chrono_B.setText(chrono_B_text);
		
		exit.setOnClickListener(new View.OnClickListener() {			
			@Override
			public void onClick(View arg0) {
				finish();	
			}
		});
		home.setOnClickListener(new View.OnClickListener() {			
			@Override
			public void onClick(View arg0) {
				Intent intent = new Intent(getApplicationContext(), FirstActivity.class);
				startActivityForResult(intent, REQUEST_FOR_EXIT);
			}
		});
	}

	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
		// TODO Auto-generated method stub
		super.onActivityResult(requestCode, resultCode, data);
		finish();
	}
}
