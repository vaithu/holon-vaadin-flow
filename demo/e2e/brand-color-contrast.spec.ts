import { expect, test } from '@playwright/test';

const brands = ['acme', 'agentpay', 'finexy', 'lime', 'mint', 'tailadmin'];
const schemes = ['light', 'dark'];

for (const brand of brands) {
  for (const scheme of schemes) {
    test(`${brand} ${scheme} semantic colours meet WCAG contrast`, async ({ page }) => {
      await page.addInitScript(({ scheme, brand }) => {
        localStorage.setItem('vaadin-theme', scheme);
        localStorage.setItem('vaadin-aura-theme', JSON.stringify({
          s: `brand-aura-${brand}.css`, p: {}, f: '',
        }));
      }, { scheme, brand });
      await page.goto('/entity-form-panel');

      const failures = await page.evaluate(() => {
        const probe = document.createElement('span');
        probe.style.cssText = 'position:fixed;inline-size:1px;block-size:1px;inset:-10px auto auto -10px';
        document.body.append(probe);
        const styles = getComputedStyle(document.documentElement);
        const surface = (token: string) => {
          probe.style.backgroundColor = `var(${token})`;
          return getComputedStyle(probe).backgroundColor;
        };
        const surface0 = surface('--surface-0');
        const pairs: Array<{ foreground: string; background: string; minimum: number }> = [
          ...['--text-primary', '--text-secondary', '--text-tertiary'].flatMap(foreground =>
            ['--surface-0', '--surface-1'].map(background => ({
              foreground,
              background,
              minimum: 4.5,
            })),
          ),
          ...['--surface-0', '--surface-1'].map(background => ({
            foreground: '--brand-text',
            background,
            minimum: 4.5,
          })),
          { foreground: '--on-brand', background: '--btn-primary-bg', minimum: 4.5 },
          { foreground: '--err-text', background: '--err-light', minimum: 4.5 },
          { foreground: '--ok-text', background: '--ok-light', minimum: 4.5 },
          { foreground: '--warn-text', background: '--warn-light', minimum: 4.5 },
          { foreground: '--info-text', background: '--info-light', minimum: 4.5 },
          ...['--surface-0', '--surface-1'].flatMap(background => [
            { foreground: '--focus-color', background, minimum: 3 },
            { foreground: '--control-border-color', background, minimum: 3 },
          ]),
        ];
        if (styles.getPropertyValue('--ta-success-fg')) {
          pairs.push(
            { foreground: '--ta-success-fg', background: '--ta-success-bg', minimum: 4.5 },
            { foreground: '--ta-warning-fg', background: '--ta-warning-bg', minimum: 4.5 },
            { foreground: '--ta-error-fg', background: '--ta-error-bg', minimum: 4.5 },
            { foreground: '--ta-info-fg', background: '--ta-info-bg', minimum: 4.5 },
          );
        }

        const canvas = document.createElement('canvas');
        const context = canvas.getContext('2d')!;
        const composite = (color: string, underlay: string) => {
          context.clearRect(0, 0, 1, 1);
          context.fillStyle = underlay;
          context.fillRect(0, 0, 1, 1);
          context.fillStyle = color;
          context.fillRect(0, 0, 1, 1);
          return [...context.getImageData(0, 0, 1, 1).data].slice(0, 3);
        };
        const luminance = (rgb: number[]) => {
          const linear = rgb.map(value => {
            const channel = value / 255;
            return channel <= 0.04045 ? channel / 12.92 : ((channel + 0.055) / 1.055) ** 2.4;
          });
          return linear[0] * 0.2126 + linear[1] * 0.7152 + linear[2] * 0.0722;
        };

        const issues = pairs.flatMap(pair => {
          probe.style.color = `var(${pair.foreground})`;
          probe.style.backgroundColor = `var(${pair.background})`;
          const computed = getComputedStyle(probe);
          const backgroundRgb = composite(computed.backgroundColor, surface0);
          const foregroundRgb = composite(
            computed.color,
            `rgb(${backgroundRgb.join(' ')})`,
          );
          const foregroundLum = luminance(foregroundRgb);
          const backgroundLum = luminance(backgroundRgb);
          const contrast = (Math.max(foregroundLum, backgroundLum) + 0.05)
            / (Math.min(foregroundLum, backgroundLum) + 0.05);
          return contrast < pair.minimum
            ? [`${pair.foreground} on ${pair.background}: ${contrast.toFixed(2)}:1 (${computed.color} on ${computed.backgroundColor})`]
            : [];
        });
        probe.remove();
        return issues;
      });

      expect(failures).toEqual([]);
    });
  }
}
