package com.zsimo.trailmakingtest;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.os.Build;
import android.os.Bundle;
import android.os.Vibrator;
import android.preference.CheckBoxPreference;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.Preference.OnPreferenceClickListener;
import android.preference.PreferenceActivity;
import android.preference.PreferenceCategory;
import android.preference.PreferenceManager;

public class Settings extends PreferenceActivity implements OnSharedPreferenceChangeListener{
	ListPreference orientation, risolution;
	SharedPreferences shared_preference; 
	CheckBoxPreference vibrazione_checkbox;
	Vibrator vibrator;
	CheckBoxPreference check_box_orientamento;
	PreferenceCategory category_schermo, effetti;
	static String default_resolution;
		
	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		addPreferencesFromResource(R.xml.setting);
		shared_preference = PreferenceManager.getDefaultSharedPreferences(this);
		shared_preference.registerOnSharedPreferenceChangeListener(this);
		
		effetti = (PreferenceCategory)findPreference(getString(R.string.key_preferencecategory_effetti));
		category_schermo = (PreferenceCategory)findPreference(getString(R.string.key_preference_category));
		vibrazione_checkbox = (CheckBoxPreference)findPreference(getString(R.string.key_vibration));
//		check_box_orientamento = (CheckBoxPreference)findPreference(getString(R.string.key_screen_orientation));
		vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
		
		orientation = (ListPreference)findPreference(getString(R.string.key_screen_orientation));	
		risolution = (ListPreference)findPreference(getString(R.string.key_resolution));			
				
			if (android.os.Build.VERSION.SDK_INT < 11 
					|| android.os.Build.VERSION.SDK_INT >13 ){
					default_resolution = getResources().getString(R.string.portrait);
			}
			else{
				default_resolution = getResources().getString(R.string.landscape);
			}		
			orientation.setDefaultValue(default_resolution);			
		
		if (android.os.Build.VERSION.SDK_INT>=11 
				&& android.os.Build.VERSION.SDK_INT < 14 ){
//			risolution.setEnabled(false);
			category_schermo.removePreference(risolution);
			}				
		
		if	(Build.MODEL.equalsIgnoreCase("MZ601"))		{
			effetti.removePreference(vibrazione_checkbox);
		}
		
		if(shared_preference.getString(getString(R.string.key_screen_orientation), default_resolution).startsWith("Po")){
			orientation.setSummary(R.string.valore_attuale_portrait);		
		}
		else{
			orientation.setSummary(R.string.valore_attuale_landscape);
		}
		
		if (shared_preference.getString(getString(R.string.key_resolution), "").contains("800")){
			risolution.setSummary(R.string.attualmente_impostato_large);
		}
		else{
			risolution.setSummary(R.string.attualmente_impostato_small);
		}		
		
	}	
	
	@Override
	public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {		
		
		if (key.equalsIgnoreCase(getString(R.string.key_screen_orientation)))
		{
			if (prefs.getString(getString(R.string.key_screen_orientation), "").startsWith("Po")){
				orientation.setSummary(R.string.valore_attuale_portrait);
			}
			else{
				orientation.setSummary(R.string.valore_attuale_landscape);
			}
		}
		
		if (key.equalsIgnoreCase(getString(R.string.key_resolution)))
		{
			if (prefs.getString(getString(R.string.key_resolution), "").contains("800")){
				risolution.setSummary(R.string.attualmente_impostato_large);
			}
			else{
				risolution.setSummary(R.string.attualmente_impostato_small);
			}
		}
		
	}
	
	

	
}
