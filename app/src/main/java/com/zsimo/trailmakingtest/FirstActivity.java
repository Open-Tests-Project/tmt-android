package com.zsimo.trailmakingtest;

import java.security.InvalidAlgorithmParameterException;

import com.zsimo.trailmakingtest.TrailMakingTestActivity.VariabiliBooleane;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

public class FirstActivity extends Activity implements OnSharedPreferenceChangeListener {
	static final int DIALOG_ID_INFO = 0;
	static final int DIALOG_ID_HELP = 1;
	EditText edit_text;
	Button start, dimostrazione_A, prova_A, dimostrazione_B, prova_B;
	LinearLayout linear_layout_bottoni;
	static final int REQUEST_FOR_RESULT = 1;
	static String nome_partecipante = "";
	static boolean visualizza_bottoni;
    static String title = "";
	public static boolean finish;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.first_activity);


        /**
         * Add in the main activity title the app full version (name + version code)
         * @author Simone Sacchi
         * @version 2018/10/15
         */
        String versionCode = String.valueOf(BuildConfig.VERSION_CODE);
        String versionName = BuildConfig.VERSION_NAME;
        String title = getString(R.string.app_name_short_title, versionName, versionCode);
        setTitle(title);

		closeOptionsMenu();

		SharedPreferences shared_preference = PreferenceManager.getDefaultSharedPreferences(this);
		shared_preference.registerOnSharedPreferenceChangeListener(this);
		edit_text = (EditText) findViewById(R.id.edit_text_partecipant_name);
		start = (Button) findViewById(R.id.button_start);
		linear_layout_bottoni = (LinearLayout)findViewById(R.id.linear_layout_accesso_diretto);
		dimostrazione_A = (Button)findViewById(R.id.button_dimostrazione_A);
		prova_A = (Button)findViewById(R.id.button_prova_A);
		dimostrazione_B = (Button)findViewById(R.id.button_dimostrazione_B);
		prova_B = (Button)findViewById(R.id.button_prova_B);
		finish = false;

//		Settings.setDefaultOrientation();

		visualizza_bottoni = shared_preference.getBoolean(getString(R.string.key_bottoni_accesso_rapido), false);
		if (visualizza_bottoni){
			linear_layout_bottoni.setVisibility(LinearLayout.VISIBLE);
		}
		else{
			linear_layout_bottoni.setVisibility(LinearLayout.INVISIBLE);
		}


		start.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				nome_partecipante = /*nome_partecipante+*/edit_text.getText().toString();
				Intent intent = new Intent(getApplicationContext(),Spiega.class);
//				intent.putExtra(KEY_NOME_PARTECIPANTE, nome_partecipante);
				startActivityForResult(intent, REQUEST_FOR_RESULT);
				VariabiliBooleane.prova_A_finita = false;
				VariabiliBooleane.prova_B_finita = false;
				VariabiliBooleane.esegui_test_completo = true;
//

			}
		});
		dimostrazione_A.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				VariabiliBooleane.prova_A_finita = false;
				VariabiliBooleane.esegui_test_completo = false;
				Intent intent = new Intent(getApplicationContext(), Dimostrazione.class);
				startActivityForResult(intent, REQUEST_FOR_RESULT);
			}
		});
		prova_A.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				VariabiliBooleane.prova_A_finita = false;
				VariabiliBooleane.esegui_test_completo = false;
				Intent intent = new Intent(getApplicationContext(), TrailMakingTestActivity.class);
				startActivityForResult(intent, REQUEST_FOR_RESULT);
			}
		});
		dimostrazione_B.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				VariabiliBooleane.prova_A_finita = true;
				VariabiliBooleane.esegui_test_completo = false;
				Intent intent = new Intent(getApplicationContext(), Dimostrazione.class);
				startActivityForResult(intent, REQUEST_FOR_RESULT);
			}
		});
		prova_B.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View arg0) {
				VariabiliBooleane.prova_A_finita = true;
				VariabiliBooleane.esegui_test_completo = false;
				Intent intent = new Intent(getApplicationContext(), TrailMakingTestActivity.class);
				startActivityForResult(intent, REQUEST_FOR_RESULT);
			}
		});
	}

	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
		super.onActivityResult(requestCode, resultCode, data);
		finish = true;
		 finish();
	}
	
	
	@Override
    protected Dialog onCreateDialog(int id) 
    {
    	super.onCreateDialog(id);
    	Dialog dialog = null;
    	switch (id) 
    	{
		case DIALOG_ID_INFO:
			Dialog customDialog = new Dialog(this);
			customDialog.setContentView(R.layout.dialog_about);
			customDialog.setTitle(getString(R.string.app_name)+"  "+ getString(R.string.versione_app));						
			dialog = customDialog;
			break;
			
		case DIALOG_ID_HELP:
			Dialog helpDialog = new Dialog(this);
			helpDialog.setContentView(R.layout.dialog_help);
			helpDialog.setTitle("Help");
			dialog = helpDialog;
			break;
		default:
			break;
		}
    	return dialog;
    }	

	@Override
	public boolean onCreateOptionsMenu(Menu menu) {
		super.onCreateOptionsMenu(menu);
		MenuInflater menu_inflater = getMenuInflater();
		menu_inflater.inflate(R.menu.menu_trail, menu);
		return true;
	}

	@Override
	public boolean onOptionsItemSelected(MenuItem item) {
		switch (item.getItemId()) {
		case R.id.info:
			 showDialog(DIALOG_ID_INFO);
			return true;

		case R.id.help:
			 showDialog(DIALOG_ID_HELP);
			return true;

		case R.id.setting:
			Intent setting_intent = new Intent(this, Settings.class);
			startActivity(setting_intent);
			return true;
			
		case R.id.score:
			Intent intent = new Intent(getApplicationContext(), Risultati.class);
			startActivityForResult(intent, REQUEST_FOR_RESULT);
			return true;

		case R.id.exit:		
			FirstActivity.finish = true;
			finish();
			return true;

		default:
			return super.onOptionsItemSelected(item);
		}
	}

	@Override
	public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {		
		if (key.equalsIgnoreCase(getString(R.string.key_bottoni_accesso_rapido)))
		{
				if (prefs.getBoolean(getString(R.string.key_bottoni_accesso_rapido), false))
					{
					linear_layout_bottoni.setVisibility(LinearLayout.VISIBLE);
					}
				else{
					linear_layout_bottoni.setVisibility(LinearLayout.INVISIBLE);
					}
		}
	}
	

}
