import { test, expect } from '@playwright/test';

test.describe('Autenticación', () => {
  test('debe redirigir al login cuando se intenta acceder sin sesión', async ({ page }) => {
    await page.goto('/inicio');

    await expect(page).toHaveURL(/\/login/);
    await expect(page.getByRole('button', { name: /iniciar sesión/i })).toBeVisible();
  });

  test('debe iniciar sesión con credenciales válidas', async ({ page }) => {
    const email = process.env['E2E_USER_EMAIL'];
    const password = process.env['E2E_USER_PASSWORD'];

    expect(email, 'Falta E2E_USER_EMAIL').toBeTruthy();
    expect(password, 'Falta E2E_USER_PASSWORD').toBeTruthy();

    await page.goto('/login');

    await page.locator('#email').fill(email!);
    await page.locator('#password').fill(password!);

    await page
      .getByRole('button', {
        name: /iniciar sesión/i,
      })
      .click();

    await expect(page).toHaveURL(/\/inicio$/);
  });

  test('debe mantener la sesión después de recargar la aplicación', async ({ page }) => {
    const email = process.env['E2E_USER_EMAIL'];
    const password = process.env['E2E_USER_PASSWORD'];

    expect(email).toBeTruthy();
    expect(password).toBeTruthy();

    await page.goto('/login');

    await page.locator('#email').fill(email!);
    await page.locator('#password').fill(password!);

    await page
      .getByRole('button', {
        name: /iniciar sesión/i,
      })
      .click();

    await expect(page).toHaveURL(/\/inicio$/);

    await page.reload();

    await expect(page).toHaveURL(/\/inicio$/);
  });

  test('no debe permitir acceder al login si ya existe una sesión', async ({ page }) => {
    const email = process.env['E2E_USER_EMAIL'];
    const password = process.env['E2E_USER_PASSWORD'];

    expect(email).toBeTruthy();
    expect(password).toBeTruthy();

    await page.goto('/login');

    await page.locator('#email').fill(email!);
    await page.locator('#password').fill(password!);

    await page
      .getByRole('button', {
        name: /iniciar sesión/i,
      })
      .click();

    await expect(page).toHaveURL(/\/inicio$/);

    await page.goto('/login');

    await expect(page).toHaveURL(/\/inicio$/);
  });

  test('debe cerrar sesión y bloquear nuevamente las rutas protegidas', async ({ page }) => {
    const email = process.env['E2E_USER_EMAIL'];
    const password = process.env['E2E_USER_PASSWORD'];

    expect(email).toBeTruthy();
    expect(password).toBeTruthy();

    await page.goto('/login');

    await page.locator('#email').fill(email!);
    await page.locator('#password').fill(password!);

    await page
      .getByRole('button', {
        name: /iniciar sesión/i,
      })
      .click();

    await expect(page).toHaveURL(/\/inicio$/);

    await page
      .getByRole('button', {
        name: 'Cerrar sesión',
      })
      .last()
      .click();

    await expect(page).toHaveURL(/\/login/);

    await page.goto('/inicio');

    await expect(page).toHaveURL(/\/login/);
  });
});
