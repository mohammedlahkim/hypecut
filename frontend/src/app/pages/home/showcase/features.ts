import { Component } from '@angular/core';
import { LucideAngularModule, LucideIconData } from 'lucide-angular';

import { Icons } from '../../../shared/ui/icons';

interface Feature {
  icon: LucideIconData;
  title: string;
  text: string;
  /** Where the homepage shows it in detail. */
  anchor: string;
}

/** Every feature of HYPECLUTCH on one screen, in the order a streamer meets them. */
@Component({
  selector: 'hc-home-features',
  imports: [LucideAngularModule],
  templateUrl: './features.html',
  styleUrl: './features.scss',
})
export class HomeFeatures {
  protected readonly groups: { label: string; title: string; items: Feature[] }[] = [
    {
      label: '01',
      title: 'Find the moments',
      items: [
        { icon: Icons.MessageSquare, title: 'Reads three chats', text: 'Twitch, Kick and YouTube, live, with nothing to install on the stream.', anchor: '#platforms' },
        { icon: Icons.Activity, title: 'Scores the hype', text: 'Every 5 seconds, against the channel’s own normal, from 0 to 100.', anchor: '#how' },
        { icon: Icons.Sparkles, title: 'Knows a real moment', text: 'Laughs and “clip it” count more. Spam, copy-paste and raids don’t.', anchor: '#moments' },
        { icon: Icons.ThumbsUp, title: 'Learns your taste', text: 'Rate moments 👍 or 👎: each stream learns the bar its moments need.', anchor: '#moments' },
      ],
    },
    {
      label: '02',
      title: 'Get the clip',
      items: [
        { icon: Icons.Video, title: 'Clip recorder', text: 'Press Record on any live stream: every highlight saves itself.', anchor: '#recorder' },
        { icon: Icons.Zap, title: 'Clip now', text: 'One button saves the 30 seconds before you pressed it.', anchor: '#your-call' },
        { icon: Icons.Gauge, title: 'Your call', text: 'Per stream: make the video, only the big moments, save for later, or nothing.', anchor: '#your-call' },
        { icon: Icons.Scissors, title: 'OBS and Twitch clips', text: 'Clips cut from your OBS recording, or real Twitch clips while you’re live.', anchor: '#auto-clip' },
      ],
    },
    {
      label: '03',
      title: 'Post and watch',
      items: [
        { icon: Icons.Smartphone, title: 'Vertical clips', text: 'Camera on top, game below, captions written for you, and a hook.', anchor: '#vertical' },
        { icon: Icons.Send, title: 'Post in one click', text: 'To YouTube Shorts, or as a draft in your TikTok app.', anchor: '#vertical' },
        { icon: Icons.LayoutGrid, title: 'The wall', text: 'Every stream you watch on one screen, each with its live score.', anchor: '#wall' },
        { icon: Icons.Flame, title: 'Hype Zone', text: 'One player that jumps to whichever stream is on fire.', anchor: '#hype-zone' },
      ],
    },
  ];
}
