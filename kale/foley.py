"""Synthesize nonmusical contact and air sounds for the game."""
import numpy as np
from scipy import signal
from scipy.io.wavfile import write
from pathlib import Path
r=np.random.default_rng(8954)
out=Path(__file__).parent/'game'
sr=44100
def t(d):return np.arange(round(d*sr))/sr
def noise(x,lo,hi):
 n=signal.sosfilt(signal.butter(3,[lo,hi],'bandpass',fs=sr,output='sos'),r.normal(size=len(x)))
 return n/np.std(n)
def decay(x,d,attack=.002):return np.exp(-x/d)*(1-np.exp(-x/attack))
def wobble(x,base,height,fall):
 return np.sin(2*np.pi*(x*base+height*fall*(1-np.exp(-x/fall))))
def echo(v,s,a):
 k=int(sr*s)
 return v+np.pad(v[:-k],(k,0))*a
def save(k,v,vol,amb=.3):
 x=np.tanh(v/np.max(abs(v))*1.32)*vol
 for i in range(5):x=echo(x,.0265+i*.01717,amb/(1+i*.33))
 x[-900:]*=np.linspace(1,0,900)
 write(out/(str(k)+'.wav'),sr,(np.clip(x,-.98,.98)*32767).astype('<i2'))
x=t(.159)
save(0,sum(wobble(x,f,30,.007)*decay(x,.029/(1+i*.32)) for i,f in enumerate([538,1121,1526,2630]))+.69*noise(x,1100,5100)*decay(x,.009),.32,.027)
x=t(.45)
save(1,wobble(x,98,88,.027)*decay(x,.074)+noise(x,83,600)*decay(x,.064)+noise(x,720,3700)*decay(x,.018)*.56,.61,.13)
x=t(1.36)
boom=noise(x,36,123)*decay(x,.28)+.95*wobble(x,47,72,.055)*decay(x,.26)+.93*noise(x,171,1200)*decay(x,.107)+noise(x,882,8103)*decay(x,.045)*1.08
for i in range(21):
 y=np.maximum(x-r.uniform(.045,.73),0)
 boom+=wobble(y,r.uniform(210,1960),118,.006)*decay(y,.017)*r.uniform(.029,.275)
save(2,boom,.9,.32)
x=t(.82)
save(3,noise(x,440,2740)*decay(x,.097,.05)+noise(x,600,11927)*decay(x,.161,.094)*.23+wobble(x,112,98,.038)*decay(x,.151),.32)
x=t(.53)
save(4,sum(wobble(x,f,14,.008)*decay(x,.087) for f in [1611,2037,2448,4722])*.24+noise(x,2600,10800)*decay(x,.023)+noise(x,110,348)*decay(x,.081)*.61,.47)
x=t(.44)
save(5,noise(x,1089,5041)*decay(x,.071,.007)+noise(x,498,1848)*decay(x,.093,.063)+.416*wobble(x,696,1289,.101)*decay(x,.092,.024)+wobble(x,164,260,.011)*decay(x,.051),.53,.13)
x=t(.845)
save(6,noise(x,32,380)*decay(x,.19,.125)+noise(x,471,2224)*decay(x,.103,.083)*.67+noise(x,123,6775)*decay(x,.021)*.681+wobble(x,61,160,.033)*decay(x,.162),.76,.15)
x=t(.479)
save(7,wobble(x,93,197,.013)*decay(x,.054)+noise(x,434,2480)*decay(x,.026)*.798+noise(x,71,659)*decay(x,.069)*.782,.53,.16)
