param(
    [string] $Encoder = 'C:/Program Files/Blackmagic Design/DaVinci Resolve/libsndfile.dll'
)
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $Encoder -PathType Leaf)) { throw 'Pass a path to a Windows libsndfile DLL with Ogg Vorbis support.' }
$Encoder = (Resolve-Path -LiteralPath $Encoder).Path
$target = Join-Path $PSScriptRoot '../src/main/resources/assets/bannerclaim/sounds/lycanthrope'
[void](New-Item -ItemType Directory -Force -Path $target)
Add-Type -TypeDefinition @"
using System;
using System.Runtime.InteropServices;

public static class MoonSoundEncoder {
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
$voices = @{ rite=1.24; shift=.84; howl=1.45; spoor=.46; claw=.41; marker=.57 }
foreach ($voice in $voices.GetEnumerator()) {
    $count = [int](24000 * $voice.Value)
    $pcm = [short[]]::new($count)
    $random = [Random]::new(916)
    $low = 0.0
    $phase = 0.0
    for ($i=0; $i -lt $count; $i++) {
        $t = $i/24000.0
        $progress = $i/[double]$count
        $noise = $random.NextDouble()*2-1
        $low = .91*$low+.09*$noise
        $edge = [Math]::Min(1.0, $t/.016)*[Math]::Min(1.0, (1-$progress)*9)
        $tau = [Math]::PI*2
        $out = switch ($voice.Key) {
            'rite' {
                $partial = 0.0
                $frequencies = @(246.94, 369.99, 493.88)
                for ($k=0; $k -lt $frequencies.Count; $k++) {
                    $elapsed = $t-.117*$k
                    if ($elapsed -lt 0) { continue }
                    $f = $frequencies[$k]
                    $partial += [Math]::Sin($tau*$elapsed*$f)*[Math]::Exp(-$elapsed*4.8)*[Math]::Min(1.0, $elapsed/.013)*.28
                    $partial += [Math]::Sin($tau*$elapsed*$f*2.711)*[Math]::Exp(-$elapsed*9.4)*.07
                }
                $partial+.08*$low
            }
            'shift' {
                $phase += $tau*(142-75*$progress)/24000
                $weight = [Math]::Sin([Math]::PI*$progress)
                $weight*(.33*[Math]::Sin($phase)+.14*[Math]::Sin($phase*2)+.52*$low+.06*$noise)
            }
            'howl' {
                $phase += $tau*(180+150*[Math]::Sin($progress*[Math]::PI)+9*[Math]::Sin($tau*$t*6))/24000
                $rise = [Math]::Pow([Math]::Sin([Math]::PI*$progress),1.4)
                $rise*(.22*[Math]::Sin($phase)+.11*[Math]::Sin(2*$phase)+.064*[Math]::Sin(3*$phase)+.12*$low)
            }
            'spoor' {
                $beat = [Math]::Exp(-[Math]::Pow(($t-.09)*16,2))+.65*[Math]::Exp(-[Math]::Pow(($t-.28)*23,2))
                $beat*(.39*$low+.085*$noise+.10*[Math]::Sin($tau*190*$t))
            }
            'claw' {
                $beat = [Math]::Exp(-[Math]::Pow(($t-.09)*19,2))+.57*[Math]::Exp(-[Math]::Pow(($t-.20)*26,2))
                $beat*(.51*$low+.16*$noise+.19*[Math]::Sin($tau*(143*$t-85*$t*$t)))
            }
            'marker' {
                $rattle = (.54*$low+.1*$noise)*[Math]::Exp(-8*$t)
                $rattle+.28*[Math]::Sin($tau*(138*$t-68*$t*$t))*[Math]::Exp(-10*$t)
            }
        }
        $pcm[$i] = [short]([Math]::Clamp($out*$edge,-.96,.96)*32767)
    }
    [MoonSoundEncoder]::Write([IO.Path]::GetFullPath((Join-Path $target ($voice.Key+'.ogg'))), $pcm)
}
