import React from 'react';
import type { HoldHeraldry } from '../../types/ledger';

interface HeraldryShieldProps {
  heraldry: HoldHeraldry;
  size?: 'xs' | 'sm' | 'md' | 'lg';
  className?: string;
  title?: string;
}

const SIZE_MAP = {
  xs: { w: 18, h: 21 },
  sm: { w: 22, h: 26 },
  md: { w: 32, h: 38 },
  lg: { w: 46, h: 54 },
};

const SHIELD_PATH = 'M 5 3 H 35 V 22 C 35 34 26 42 20 45 C 14 42 5 34 5 22 Z';

export const HeraldryShield: React.FC<HeraldryShieldProps> = ({
  heraldry,
  size = 'sm',
  className = '',
  title,
}) => {
  const { w, h } = SIZE_MAP[size];
  const clipId = React.useId();

  return (
    <svg
      width={w}
      height={h}
      viewBox="0 0 40 48"
      className={`shrink-0 drop-shadow-[0_1px_2px_rgba(0,0,0,0.35)] ${className}`}
      role="img"
      aria-label={title || 'Hold heraldry crest'}
    >
      {title && <title>{title}</title>}
      <defs>
        <clipPath id={clipId}>
          <path d={SHIELD_PATH} />
        </clipPath>
      </defs>

      {/* Shield Field & Heraldic Division */}
      <g clipPath={`url(#${clipId})`}>
        <rect x="0" y="0" width="40" height="48" fill={heraldry.primary} />

        {heraldry.pattern === 'per_pale' && (
          <rect x="20" y="0" width="20" height="48" fill={heraldry.secondary} />
        )}

        {heraldry.pattern === 'per_fess' && (
          <path
            d="M 0 23 Q 10 19, 20 23 T 40 23 V 48 H 0 Z"
            fill={heraldry.secondary}
          />
        )}

        {heraldry.pattern === 'chevron' && (
          <path
            d="M 0 34 L 20 17 L 40 34 L 40 44 L 20 27 L 0 44 Z"
            fill={heraldry.secondary}
          />
        )}

        {heraldry.pattern === 'cross' && (
          <>
            <rect x="16.5" y="0" width="7" height="48" fill={heraldry.secondary} />
            <rect x="0" y="18.5" width="40" height="7" fill={heraldry.secondary} />
          </>
        )}

        {heraldry.pattern === 'quartered' && (
          <>
            <rect x="20" y="0" width="20" height="22" fill={heraldry.secondary} />
            <rect x="0" y="22" width="20" height="26" fill={heraldry.secondary} />
          </>
        )}

        {/* Subtle heraldic sheen */}
        <path
          d="M 5 3 H 20 V 45 C 14 42 5 34 5 22 Z"
          fill="rgba(255,255,255,0.08)"
        />

        {/* Central Charge */}
        {heraldry.charge === 'crown' && (
          <path
            d="M 11 27 L 10 16 L 15.5 21 L 20 13.5 L 24.5 21 L 30 16 L 29 27 Z M 11.5 29 H 28.5 V 31.5 H 11.5 Z"
            fill={heraldry.chargeColor}
            stroke="rgba(0,0,0,0.45)"
            strokeWidth="0.9"
            strokeLinejoin="round"
          />
        )}

        {heraldry.charge === 'oak' && (
          <g
            fill={heraldry.chargeColor}
            stroke="rgba(0,0,0,0.4)"
            strokeWidth="0.8"
          >
            <circle cx="20" cy="15.5" r="5.5" />
            <circle cx="15" cy="19" r="4.2" />
            <circle cx="25" cy="19" r="4.2" />
            <rect x="18.2" y="21" width="3.6" height="11" rx="0.8" />
          </g>
        )}

        {heraldry.charge === 'anchor' && (
          <g
            fill="none"
            stroke={heraldry.chargeColor}
            strokeWidth="2.4"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <circle cx="20" cy="13" r="2.6" />
            <line x1="20" y1="15.6" x2="20" y2="32" />
            <line x1="14.5" y1="20" x2="25.5" y2="20" />
            <path d="M 12.5 26.5 C 13 31.5, 16.5 33.5, 20 33.5 C 23.5 33.5, 27 31.5, 27.5 26.5" />
          </g>
        )}

        {heraldry.charge === 'tower' && (
          <path
            d="M 13 13 H 16 V 16 H 18.5 V 13 H 21.5 V 16 H 24 V 13 H 27 V 20 L 25.5 22 V 32 H 14.5 V 22 L 13 20 Z M 18 25 H 22 V 32 H 18 Z"
            fill={heraldry.chargeColor}
            fillRule="evenodd"
            stroke="rgba(0,0,0,0.45)"
            strokeWidth="0.8"
            strokeLinejoin="round"
          />
        )}

        {heraldry.charge === 'sword' && (
          <path
            d="M 20 10 L 22.3 15 V 25.5 H 27 V 28 H 21.7 V 33.5 H 18.3 V 28 H 13 V 25.5 H 17.7 V 15 Z"
            fill={heraldry.chargeColor}
            stroke="rgba(0,0,0,0.45)"
            strokeWidth="0.85"
            strokeLinejoin="round"
          />
        )}

        {heraldry.charge === 'sun' && (
          <g fill={heraldry.chargeColor} stroke="rgba(0,0,0,0.4)" strokeWidth="0.7">
            <path d="M 20 11 L 21.8 16.2 L 26.8 13.8 L 24.4 18.8 L 29.6 21 L 24.4 23.2 L 26.8 28.2 L 21.8 25.8 L 20 31 L 18.2 25.8 L 13.2 28.2 L 15.6 23.2 L 10.4 21 L 15.6 18.8 L 13.2 13.8 L 18.2 16.2 Z" />
            <circle cx="20" cy="21" r="4.2" />
          </g>
        )}

        {heraldry.charge === 'crescent' && (
          <path
            d="M 24.8 13.5 A 9 9 0 1 0 24.8 29.5 A 6.8 6.8 0 1 1 24.8 13.5 Z"
            fill={heraldry.chargeColor}
            stroke="rgba(0,0,0,0.45)"
            strokeWidth="0.85"
            strokeLinejoin="round"
          />
        )}

        {heraldry.charge === 'axe' && (
          <path
            d="M 18.5 11 H 21.5 V 34 H 18.5 Z M 21.5 14 C 25.5 13 28.5 15.5 29 19.5 C 28.5 23.5 25.5 25.5 21.5 24.5 Z M 18.5 15.5 C 15.5 15 13 17 12.5 19.5 C 13 22 15.5 23.5 18.5 23 Z"
            fill={heraldry.chargeColor}
            stroke="rgba(0,0,0,0.45)"
            strokeWidth="0.8"
            strokeLinejoin="round"
          />
        )}
      </g>

      {/* Metallic Shield Trim */}
      <path
        d={SHIELD_PATH}
        fill="none"
        stroke="#D4AF6A"
        strokeWidth="1.9"
        strokeLinejoin="round"
      />
    </svg>
  );
};
