/*
** BoomDroid's copy of Raze's source/common/platform/posix/sdl/i_joystick.cpp (Raze 1.11.0),
** used in its place by boomdroid.cmake. Every change is marked "BoomDroid".
**
** Why: Raze 1.11 reads controllers through SDL's *raw joystick* API, which only knows
** "axis 1, axis 2..." and "button 1, button 2..." in whatever order the device reports them.
** On Android that went wrong in two ways:
**   - the triggers rest at -1 there, and Raze's default layout uses the left trigger's axis
**     for looking up and down, so the player looked up (and drifted) with nothing pressed;
**   - Raze's controller names (pad_a, ltrigger, lshoulder...) are only made on Windows, so
**     our button layout never applied.
** SDL's *game controller* API fixes both: it names every stick, trigger and button the
** Xbox way on every device, and triggers rest at 0. UZDoom (newer) already reads controllers
** this way; this is a small version of the same idea. Devices that aren't game
** controllers still go the old way.
*/
/*
** i_joystick.cpp
**
**---------------------------------------------------------------------------
** Copyright 2005-2016 Randy Heit
** All rights reserved.
**
** Redistribution and use in source and binary forms, with or without
** modification, are permitted provided that the following conditions
** are met:
**
** 1. Redistributions of source code must retain the above copyright
**    notice, this list of conditions and the following disclaimer.
** 2. Redistributions in binary form must reproduce the above copyright
**    notice, this list of conditions and the following disclaimer in the
**    documentation and/or other materials provided with the distribution.
** 3. The name of the author may not be used to endorse or promote products
**    derived from this software without specific prior written permission.
**
** THIS SOFTWARE IS PROVIDED BY THE AUTHOR ``AS IS'' AND ANY EXPRESS OR
** IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES
** OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
** IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY DIRECT, INDIRECT,
** INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
** NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
** DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
** THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
** (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF
** THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
**---------------------------------------------------------------------------
**
*/
#include <SDL.h>

#include "basics.h"
#include "cmdlib.h"

#include "m_joy.h"
#include "keydef.h"

#define DEFAULT_DEADZONE 0.25f;

// Very small deadzone so that floating point magic doesn't happen
#define MIN_DEADZONE 0.000001f

class SDLInputJoystick: public IJoystickConfig
{
public:
	SDLInputJoystick(int DeviceIndex) : DeviceIndex(DeviceIndex), Multiplier(1.0f) , Enabled(true)
	{
		// BoomDroid: a game controller is opened as one, so its parts have names.
		if(SDL_IsGameController(DeviceIndex))
		{
			Controller = SDL_GameControllerOpen(DeviceIndex);
			Device = Controller ? SDL_GameControllerGetJoystick(Controller) : NULL;
			if(Device != NULL)
			{
				NumAxes = SDL_CONTROLLER_AXIS_MAX; // left X/Y, right X/Y, left and right trigger
				NumHats = 0;                       // the D-pad is four buttons
				SetDefaultConfig();
			}
			return;
		}
		Device = SDL_JoystickOpen(DeviceIndex);
		if(Device != NULL)
		{
			NumAxes = SDL_JoystickNumAxes(Device);
			NumHats = SDL_JoystickNumHats(Device);

			SetDefaultConfig();
		}
	}
	~SDLInputJoystick()
	{
		if(Device != NULL)
			M_SaveJoystickConfig(this);
		if(Controller != NULL)
			SDL_GameControllerClose(Controller); // BoomDroid
		else
			SDL_JoystickClose(Device);
	}

	bool IsValid() const
	{
		return Device != NULL;
	}

	FString GetName()
	{
		return SDL_JoystickName(Device);
	}
	float GetSensitivity()
	{
		return Multiplier;
	}
	void SetSensitivity(float scale)
	{
		Multiplier = scale;
	}

	int GetNumAxes()
	{
		return NumAxes + NumHats*2;
	}
	float GetAxisDeadZone(int axis)
	{
		return Axes[axis].DeadZone;
	}
	EJoyAxis GetAxisMap(int axis)
	{
		return Axes[axis].GameAxis;
	}
	const char *GetAxisName(int axis)
	{
		return Axes[axis].Name.GetChars();
	}
	float GetAxisScale(int axis)
	{
		return Axes[axis].Multiplier;
	}

	void SetAxisDeadZone(int axis, float zone)
	{
		Axes[axis].DeadZone = clamp(zone, MIN_DEADZONE, 1.f);
	}
	void SetAxisMap(int axis, EJoyAxis gameaxis)
	{
		Axes[axis].GameAxis = gameaxis;
	}
	void SetAxisScale(int axis, float scale)
	{
		Axes[axis].Multiplier = scale;
	}

	// Used by the saver to not save properties that are at their defaults.
	bool IsSensitivityDefault()
	{
		return Multiplier == 1.0f;
	}
	bool IsAxisDeadZoneDefault(int axis)
	{
		return Axes[axis].DeadZone <= MIN_DEADZONE;
	}
	bool IsAxisMapDefault(int axis)
	{
		if(Controller != NULL) // BoomDroid
			return Axes[axis].GameAxis == ControllerAxes[axis];
		if(axis >= 5)
			return Axes[axis].GameAxis == JOYAXIS_None;
		return Axes[axis].GameAxis == DefaultAxes[axis];
	}
	bool IsAxisScaleDefault(int axis)
	{
		return Axes[axis].Multiplier == 1.0f;
	}

	void SetDefaultConfig()
	{
		for(int i = 0;i < GetNumAxes();i++)
		{
			AxisInfo info;
			if(Controller != NULL) // BoomDroid: named sticks, Xbox-style default layout
			{
				info.Name = ControllerAxisNames[i];
				info.DeadZone = DEFAULT_DEADZONE;
				info.Multiplier = 1.0f;
				info.Value = 0.0;
				info.ButtonValue = 0;
				info.GameAxis = ControllerAxes[i];
				Axes.Push(info);
				continue;
			}
			if(i < NumAxes)
				info.Name.Format("Axis %d", i+1);
			else
				info.Name.Format("Hat %d (%c)", (i-NumAxes)/2 + 1, (i-NumAxes)%2 == 0 ? 'x' : 'y');
			info.DeadZone = DEFAULT_DEADZONE;
			info.Multiplier = 1.0f;
			info.Value = 0.0;
			info.ButtonValue = 0;
			if(i >= 5)
				info.GameAxis = JOYAXIS_None;
			else
				info.GameAxis = DefaultAxes[i];
			Axes.Push(info);
		}
	}

	bool GetEnabled()
	{
		return Enabled;
	}
	
	void SetEnabled(bool enabled)
	{
		Enabled = enabled;
	}

	bool AllowsEnabledInBackground() { return false; }
	bool GetEnabledInBackground() { return false; }
	void SetEnabledInBackground(bool enabled) {}

	FString GetIdentifier()
	{
		char id[16];
		// BoomDroid: a different name, so settings saved for the raw layout aren't reused.
		snprintf(id, countof(id), Controller != NULL ? "GC:%d" : "JS:%d", DeviceIndex);
		return id;
	}

	void AddAxes(float axes[NUM_JOYAXIS])
	{
		// Add to game axes.
		for (int i = 0; i < GetNumAxes(); ++i)
		{
			if(Axes[i].GameAxis != JOYAXIS_None)
				axes[Axes[i].GameAxis] -= float(Axes[i].Value * Multiplier * Axes[i].Multiplier);
		}
	}

	// BoomDroid: read a game controller by name, and send Raze's own controller keys
	// (pad_a, ltrigger, dpadup...), the same ones Windows controllers make.
	void ProcessController()
	{
		for (int i = 0; i < NumAxes; ++i)
		{
			uint8_t unused = 0;
			// -32768..32767 for sticks, 0..32767 for triggers (0 = let go).
			Axes[i].Value = SDL_GameControllerGetAxis(Controller, (SDL_GameControllerAxis)i) / 32767.0;
			Axes[i].Value = Joy_RemoveDeadZone(Axes[i].Value, Axes[i].DeadZone, &unused);
		}

		// Sticks as keys too (menus use them): right, left, down, up, like Raze's other code.
		int left = Joy_XYAxesToButtons(Axes[0].Value, Axes[1].Value);
		Joy_GenerateButtonEvents(LeftStickKeys, left, 4, KEY_PAD_LTHUMB_RIGHT);
		LeftStickKeys = left;
		int right = Joy_XYAxesToButtons(Axes[2].Value, Axes[3].Value);
		Joy_GenerateButtonEvents(RightStickKeys, right, 4, KEY_PAD_RTHUMB_RIGHT);
		RightStickKeys = right;

		// Buttons, in SDL's order (SDL_CONTROLLER_BUTTON_A, _B, ...), then the two triggers,
		// which count as pressed past halfway. 0 = no key (the Guide/home button).
		static const int keys[] = {
			KEY_PAD_A, KEY_PAD_B, KEY_PAD_X, KEY_PAD_Y,
			KEY_PAD_BACK, 0, KEY_PAD_START, KEY_PAD_LTHUMB, KEY_PAD_RTHUMB,
			KEY_PAD_LSHOULDER, KEY_PAD_RSHOULDER,
			KEY_PAD_DPAD_UP, KEY_PAD_DPAD_DOWN, KEY_PAD_DPAD_LEFT, KEY_PAD_DPAD_RIGHT,
			KEY_PAD_LTRIGGER, KEY_PAD_RTRIGGER,
		};
		const int numkeys = int(countof(keys));
		int buttons = 0;
		for (int b = 0; b < 15; ++b)
			if (keys[b] != 0 && SDL_GameControllerGetButton(Controller, (SDL_GameControllerButton)b))
				buttons |= 1 << b;
		if (Axes[SDL_CONTROLLER_AXIS_TRIGGERLEFT].Value > 0.5) buttons |= 1 << 15;
		if (Axes[SDL_CONTROLLER_AXIS_TRIGGERRIGHT].Value > 0.5) buttons |= 1 << 16;
		Joy_GenerateButtonEvents(ButtonKeys, buttons, numkeys, keys);
		ButtonKeys = buttons;
	}

	void ProcessInput()
	{
		uint8_t buttonstate;

		if (Controller != NULL) // BoomDroid
		{
			ProcessController();
			return;
		}

		for (int i = 0; i < NumAxes; ++i)
		{
			buttonstate = 0;

			Axes[i].Value = SDL_JoystickGetAxis(Device, i)/32767.0;
			Axes[i].Value = Joy_RemoveDeadZone(Axes[i].Value, Axes[i].DeadZone, &buttonstate);

			// Map button to axis
			// X and Y are handled differently so if we have 2 or more axes then we'll use that code instead.
			if (NumAxes == 1 || (i >= 2 && i < NUM_JOYAXISBUTTONS))
			{
				Joy_GenerateButtonEvents(Axes[i].ButtonValue, buttonstate, 2, KEY_JOYAXIS1PLUS + i*2);
				Axes[i].ButtonValue = buttonstate;
			}
		}

		if(NumAxes > 1)
		{
			buttonstate = Joy_XYAxesToButtons(Axes[0].Value, Axes[1].Value);
			Joy_GenerateButtonEvents(Axes[0].ButtonValue, buttonstate, 4, KEY_JOYAXIS1PLUS);
			Axes[0].ButtonValue = buttonstate;
		}

		// Map POV hats to buttons and axes.  Why axes?  Well apparently I have
		// a gamepad where the left control stick is a POV hat (instead of the
		// d-pad like you would expect, no that's pressure sensitive).  Also
		// KDE's joystick dialog maps them to axes as well.
		for (int i = 0; i < NumHats; ++i)
		{
			AxisInfo &x = Axes[NumAxes + i*2];
			AxisInfo &y = Axes[NumAxes + i*2 + 1];

			buttonstate = SDL_JoystickGetHat(Device, i);

			// If we're going to assume that we can pass SDL's value into
			// Joy_GenerateButtonEvents then we might as well assume the format here.
			if(buttonstate & 0x1) // Up
				y.Value = -1.0;
			else if(buttonstate & 0x4) // Down
				y.Value = 1.0;
			else
				y.Value = 0.0;
			if(buttonstate & 0x2) // Left
				x.Value = 1.0;
			else if(buttonstate & 0x8) // Right
				x.Value = -1.0;
			else
				x.Value = 0.0;

			if(i < 4)
			{
				Joy_GenerateButtonEvents(x.ButtonValue, buttonstate, 4, KEY_JOYPOV1_UP + i*4);
				x.ButtonValue = buttonstate;
			}
		}
	}

protected:
	struct AxisInfo
	{
		FString Name;
		float DeadZone;
		float Multiplier;
		EJoyAxis GameAxis;
		double Value;
		uint8_t ButtonValue;
	};
	static const EJoyAxis DefaultAxes[5];
	static const EJoyAxis ControllerAxes[SDL_CONTROLLER_AXIS_MAX]; // BoomDroid
	static const char *const ControllerAxisNames[SDL_CONTROLLER_AXIS_MAX];
	SDL_GameController	*Controller = NULL;
	int					LeftStickKeys = 0, RightStickKeys = 0, ButtonKeys = 0;

	int					DeviceIndex;
	SDL_Joystick		*Device;

	float				Multiplier;
	bool				Enabled;
	TArray<AxisInfo>	Axes;
	int					NumAxes;
	int					NumHats;

	friend class SDLInputJoystickManager;
};

// [Nash 4 Feb 2024] seems like on Linux, the third axis is actually the Left Trigger, resulting in the player uncontrollably looking upwards.
const EJoyAxis SDLInputJoystick::DefaultAxes[5] = {JOYAXIS_Side, JOYAXIS_Forward, JOYAXIS_None, JOYAXIS_Yaw, JOYAXIS_Pitch};
// BoomDroid: left stick moves, right stick turns and looks, triggers are buttons only.
const EJoyAxis SDLInputJoystick::ControllerAxes[SDL_CONTROLLER_AXIS_MAX] = {
	JOYAXIS_Side, JOYAXIS_Forward, JOYAXIS_Yaw, JOYAXIS_Pitch, JOYAXIS_None, JOYAXIS_None};
const char *const SDLInputJoystick::ControllerAxisNames[SDL_CONTROLLER_AXIS_MAX] = {
	"Left stick X", "Left stick Y", "Right stick X", "Right stick Y", "Left trigger", "Right trigger"};

class SDLInputJoystickManager
{
public:
	SDLInputJoystickManager()
	{
		bool anyController = false;
		for(int i = 0;i < SDL_NumJoysticks();i++)
		{
			SDLInputJoystick *device = new SDLInputJoystick(i);
			if(device->IsValid())
			{
				Joysticks.Push(device);
				anyController |= device->Controller != NULL;
			}
			else
				delete device;
		}
		// BoomDroid: SDL also reports a game controller's buttons as raw "joy1, joy2..."
		// events, which Raze's menus act on too (so A would count twice). We send pad_a etc.
		// ourselves, so switch the raw button events off. The buttons' state is still read.
		if(anyController)
		{
			SDL_EventState(SDL_JOYBUTTONDOWN, SDL_IGNORE);
			SDL_EventState(SDL_JOYBUTTONUP, SDL_IGNORE);
		}
	}
	~SDLInputJoystickManager()
	{
		for(unsigned int i = 0;i < Joysticks.Size();i++)
			delete Joysticks[i];
	}

	void AddAxes(float axes[NUM_JOYAXIS])
	{
		for(unsigned int i = 0;i < Joysticks.Size();i++)
			Joysticks[i]->AddAxes(axes);
	}
	void GetDevices(TArray<IJoystickConfig *> &sticks)
	{
		for(unsigned int i = 0;i < Joysticks.Size();i++)
		{
			M_LoadJoystickConfig(Joysticks[i]);
			sticks.Push(Joysticks[i]);
		}
	}

	void ProcessInput() const
	{
		for(unsigned int i = 0;i < Joysticks.Size();++i)
			if(Joysticks[i]->Enabled) Joysticks[i]->ProcessInput();
	}
protected:
	TArray<SDLInputJoystick *> Joysticks;
};
static SDLInputJoystickManager *JoystickManager;

void I_StartupJoysticks()
{
#ifndef NO_SDL_JOYSTICK
	// BoomDroid: the game controller part of SDL too.
	if(SDL_InitSubSystem(SDL_INIT_JOYSTICK | SDL_INIT_GAMECONTROLLER) >= 0)
		JoystickManager = new SDLInputJoystickManager();
#endif
}
void I_ShutdownInput()
{
	if(JoystickManager)
	{
		delete JoystickManager;
		SDL_QuitSubSystem(SDL_INIT_JOYSTICK | SDL_INIT_GAMECONTROLLER);
	}
}

void I_GetJoysticks(TArray<IJoystickConfig *> &sticks)
{
	sticks.Clear();

	if (JoystickManager)
		JoystickManager->GetDevices(sticks);
}

void I_GetAxes(float axes[NUM_JOYAXIS])
{
	for (int i = 0; i < NUM_JOYAXIS; ++i)
	{
		axes[i] = 0;
	}
	if (use_joystick && JoystickManager)
	{
		JoystickManager->AddAxes(axes);
	}
}

void I_ProcessJoysticks()
{
	if (use_joystick && JoystickManager)
		JoystickManager->ProcessInput();
}

IJoystickConfig *I_UpdateDeviceList()
{
	return NULL;
}
