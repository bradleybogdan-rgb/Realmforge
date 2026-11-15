import numpy as np, subprocess
from scipy.signal import butter,sosfilt
from pathlib import Path
from scipy.io.wavfile import write
root=Path('/mnt/data/realmforge_v17_work/sounds');root.mkdir(parents=True,exist_ok=True)
S=44100
rng=np.random.default_rng(34131)
def filt(x,f,kind='low'):
    return sosfilt(butter(3,min(f,18000),fs=S,btype=kind,output='sos'),x)
def attack_env(t,attack=.08,release=.45):
    end=t[-1]
    return np.minimum(1,np.clip(t/attack,0,1))*np.minimum(1,np.clip((end-t)/release,0,1))
def norm(x,gain=.8):
    x=np.tanh(x*1.5)
    return (np.clip(x/(max(.001,np.max(np.abs(x))))*gain,-.98,.98)*32767).astype('int16')
def save(name,x):
    wav=root/(name+'.wav');ogg=root/(name+'.ogg');write(wav,S,norm(x))
    subprocess.run(['ffmpeg','-y','-v','error','-i',str(wav),'-c:a','libvorbis','-q:a','5','-ac','1',str(ogg)],check=True)
    wav.unlink()
    print(name,ogg.stat().st_size, 'bytes',len(x)/S,'sec')
# Main breath: sub rumble, hard gas roar, crackling turbulence (not ghast ignition)
t=np.arange(int(3.8*S))/S
noise=rng.standard_normal(len(t)); noise2=rng.standard_normal(len(t));
rumble=filt(noise,180); pressure=filt(noise2,1150)
crackle=rng.standard_normal(len(t))*np.clip(np.sin(2*np.pi*31*t + 1.5*np.sin(2*np.pi*3.7*t))**8,0,1)
shudder=(.83+.17*np.sin(2*np.pi*8*t)+.12*np.sin(2*np.pi*17.4*t))
ignite=np.exp(-t*12)*(np.sin(2*np.pi*71*t)+.65*filt(noise,390))
breath=attack_env(t,.11,.58) * (1.15*rumble+1.25*pressure+0.32*crackle)*shudder+ .42*ignite
save('breath',breath)
# Roar: dissonant harmonics via chirping thick throaty harmonic tones and growl noise
t=np.arange(int(2.85*S))/S
f0=62+35*np.exp(-t*2.0)+2.5*np.sin(2*np.pi*5*t)
phase=2*np.pi*np.cumsum(f0)/S
vowels=sum(np.sin(phase*k+np.sin(t*8.6*k)*.5)/(k**.80) for k in range(1,13))
noise=filt(rng.standard_normal(len(t)),750)
roar=attack_env(t,.10,.78)*(.45*vowels+.83*noise*(.7+.3*np.sin(2*np.pi*22*t)))
save('call',roar)
# Wings: bassy membrane swoosh
t=np.arange(int(1.55*S))/S
noise=rng.standard_normal(len(t)); swoosh=filt(noise,1250)
beat=np.exp(-((t-.38)/.23)**2)+.80*np.exp(-((t-.95)/.25)**2)
wing=(swoosh*beat+.75*filt(noise,135)*beat)*attack_env(t,.05,.25)
save('wing',wing)
# Claws: short metallic-scrape crunch, no vanilla arrow/guns
t=np.arange(int(.76*S))/S
n=rng.standard_normal(len(t))
claw=(filt(n,1400)+.75*filt(n,650))*np.exp(-t*6)*np.minimum(1,t/.015)
claw+=.25*np.sin(2*np.pi*(120-50*t)*t)*np.exp(-t*13)
save('claw',claw)
# Storm: deep crack and electrical noise click, optional for future
# Poison: low turbulent exhalation (use distinct event registration in a later source release)
t=np.arange(int(2.8*S))/S
n=rng.standard_normal(len(t));n2=rng.standard_normal(len(t))
gas=(.9*filt(n,500)+.4*filt(n2,2300))*(.78+.22*np.sin(2*np.pi*5.5*t))*attack_env(t,.10,.60)
save('poison_exhale',gas)
