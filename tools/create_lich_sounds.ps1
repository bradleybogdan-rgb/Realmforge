param(
    [string] $Encoder = 'C:/Program Files/Blackmagic Design/DaVinci Resolve/libsndfile.dll'
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $Encoder -PathType Leaf)) { throw 'Pass a path to a Windows libsndfile DLL with Ogg Vorbis support.' }
$Encoder = (Resolve-Path -LiteralPath $Encoder).Path
$target = Join-Path $PSScriptRoot '../src/main/resources/assets/bannerclaim/sounds/lich'
[void](New-Item -ItemType Directory -Force -Path $target)
Add-Type -TypeDefinition @"
using System;
using System.Runtime.InteropServices;

public static class LichSoundEncoder {
    [StructLayout(LayoutKind.Sequential)]
    private struct SoundInfo {
        public long Frames;
        public int Rate, Channels, Format, Sections, Seekable;
    }

    [DllImport(@"$Encoder", CallingConvention=CallingConvention.Cdecl, CharSet=CharSet.Unicode)]
    private static extern IntPtr sf_wchar_open(string file, int mode, ref SoundInfo info);
    [DllImport(@"$Encoder", CallingConvention=CallingConvention.Cdecl)]
    private static extern long sf_writef_short(IntPtr file, short[] samples, long frames);
    [DllImport(@"$Encoder", CallingConvention=CallingConvention.Cdecl)]
    private static extern int sf_close(IntPtr file);

    public static void Write(string path, short[] samples) {
        SoundInfo info = new SoundInfo { Rate=24000, Channels=1, Format=0x200060 };
        IntPtr handle = sf_wchar_open(path, 0x20, ref info);
        if (handle==IntPtr.Zero) throw new Exception("Could not open Ogg Vorbis output.");
        long frames = sf_writef_short(handle, samples, samples.Length);
        int result = sf_close(handle);
        if (frames!=samples.Length || result!=0) throw new Exception("Incomplete Ogg Vorbis output.");
    }
}
"@
$voices=@{ bind=@(1.5,130.8,1.61); bone=@(.34,198,2.77); echo=@(.83,466,1.5);
    ink=@(.52,247,2.16); return=@(1.1,98,1.49); seal=@(.73,155.6,2.05) }
foreach($voice in $voices.GetEnumerator()){
    $seconds,$fundamental,$ratio=$voice.Value
    $count=[int](24000*$seconds)
    $pcm=[short[]]::new($count)
    $random=[Random]::new(721+$voice.Key.Length)
    $low=0.0
    $tau=2*[Math]::PI
    for($i=0;$i -lt $count;$i++){
        $t=$i/24000.0
        $n=$random.NextDouble()*2-1
        $low=.90*$low+.10*$n
        $on=[Math]::Min(1,$t/.013)
        $off=[Math]::Min(1,($seconds-$t)/.11)
        $decay=[Math]::Exp(-$t*(3/$seconds))
        $body=.23*[Math]::Sin($tau*$fundamental*($t-.14*$t*$t/$seconds))*$decay
        $metal=.16*[Math]::Sin($tau*$fundamental*$ratio*$t)*[Math]::Exp(-$t*(5/$seconds))
        $grain=(.28*$low+.024*$n)*[Math]::Exp(-9*$t)
        $tail=0.0
        if($voice.Key -in @('bind','echo','return') -and $t -gt .118){
            $lag=$t-.118
            $tail=.15*[Math]::Sin($tau*$lag*$fundamental*2.01)*[Math]::Exp(-$lag*4)*[Math]::Min(1,$lag/.02)
        }
        $pcm[$i]=[short]([Math]::Max(-.95,[Math]::Min(.95,($body+$metal+$grain+$tail)*$on*$off))*32767)
    }
    [LichSoundEncoder]::Write([IO.Path]::GetFullPath((Join-Path $target ($voice.Key+'.ogg'))),$pcm)
}