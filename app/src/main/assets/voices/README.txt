Built-in voice clips
====================

Drop audio files (.mp3, .ogg, .m4a, .wav, .aac, .opus) into these folders.
The app picks one file at random from the right folder each time; any file
names work, and you can add as many variations as you like.

  voices/ar/power_back/   The alarm: clips play one after another in random order
                          until the user stops/snoozes it, for at most 10 minutes
  voices/ar/warning/      Played once at the start of the 30-second skip countdown;
                          cut off at once if the user touches the app, leaves it,
                          or turns the screen off
  voices/ar/switch_on/    Main switch click: a file with the word "off" in its name
                          plays when switching off, the others when switching on

Use plain English file names: lowercase letters, digits and underscores only.

  voices/en/...           Same three folders for English.

Arabic is the default voice language. The app uses the voice language chosen in
Settings, then Arabic, then English. If all of those folders are empty, the alarm
uses the phone's ringtone, the warning uses the notification sound, and the
switch makes no sound.
