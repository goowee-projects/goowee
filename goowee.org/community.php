<?php
/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
declare(strict_types=1);

ini_set('session.use_strict_mode', '1');
session_set_cookie_params([
    'httponly' => true,
    'secure' => isset($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off',
    'samesite' => 'Lax',
]);
session_start();
header('Cache-Control: no-store, private');

function escapeHtml(string $value): string
{
    return htmlspecialchars($value, ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

$name = '';
$email = '';
$errors = [];
$success = false;

if (isset($_SESSION['community_flash'])) {
    $success = true;
    unset($_SESSION['community_flash']);
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $honeypot = $_POST['website'] ?? '';
    if (is_string($honeypot) && trim($honeypot) !== '') {
        $_SESSION['community_flash'] = true;
        header('Location: community.php', true, 303);
        exit;
    }

    $submittedToken = $_POST['csrf_token'] ?? '';
    $sessionToken = $_SESSION['community_csrf_token'] ?? '';
    if (!is_string($submittedToken) || !is_string($sessionToken) || !hash_equals($sessionToken, $submittedToken)) {
        $errors[] = 'Your form session expired. Please try again.';
    }

    $name = isset($_POST['name']) && is_string($_POST['name']) ? trim($_POST['name']) : '';
    $email = isset($_POST['email']) && is_string($_POST['email']) ? trim($_POST['email']) : '';

    if (!mb_check_encoding($name, 'UTF-8') || mb_strlen($name, 'UTF-8') < 1 || mb_strlen($name, 'UTF-8') > 100) {
        $errors[] = 'Enter your name (up to 100 characters).';
    } elseif (preg_match('/[\p{Cc}]/u', $name) === 1) {
        $errors[] = 'The name contains unsupported characters.';
    }

    if (strlen($email) > 254 || filter_var($email, FILTER_VALIDATE_EMAIL) === false) {
        $errors[] = 'Enter a valid email address.';
    }

    $lastSentAt = $_SESSION['community_last_sent_at'] ?? 0;
    if (is_int($lastSentAt) && $lastSentAt > time() - 60) {
        $errors[] = 'Please wait a minute before sending another request.';
    }

    if ($errors === []) {
        $recipient = base64_decode('Zy5zYXJ0b3JpQGdtYWlsLmNvbQ==', true);
        if ($recipient === false) {
            error_log('Community invitation recipient could not be decoded.');
            $errors[] = 'We could not send your request right now. Please try again later.';
        }
        $subject = 'Goowee community invitation request';
        $message = implode("\r\n", [
            'New Goowee community invitation request',
            '',
            'Name: ' . $name,
            'Email: ' . $email,
            '',
            'To send an invitation go here: https://goowee-community.slack.com/',
            '',
            'Submitted through https://www.goowee.org/community.php',
        ]);
        $headers = [
            'From: Goowee Community <no-reply@goowee.org>',
            'Reply-To: ' . $email,
            'MIME-Version: 1.0',
            'Content-Type: text/plain; charset=UTF-8',
        ];

        if ($errors === [] && mail($recipient, $subject, $message, implode("\r\n", $headers))) {
            $_SESSION['community_last_sent_at'] = time();
            $_SESSION['community_flash'] = true;
            header('Location: community.php', true, 303);
            exit;
        }

        if ($errors === []) {
            error_log('Community invitation request email could not be queued.');
            $errors[] = 'We could not send your request right now. Please try again later.';
        }
    }
}

if (!isset($_SESSION['community_csrf_token'])) {
    $_SESSION['community_csrf_token'] = bin2hex(random_bytes(32));
}
$csrfToken = $_SESSION['community_csrf_token'];
?>
<!doctype html>
<html lang="en">
<head>
    <!-- Google Tag Manager -->
    <script async src="https://www.googletagmanager.com/gtm.js?id=GTM-WDH6HHHZ"></script>
    <script>
        window.dataLayer = window.dataLayer || [];

        function gtag() {
            dataLayer.push(arguments);
        }

        gtag('js', new Date());
    </script>
    <meta charset="UTF-8"/>
    <script>
        (() => {
            let choice = 'system';
            try {
                const savedChoice = localStorage.getItem('goowee-theme');
                if (['system', 'light', 'dark'].includes(savedChoice)) {
                    choice = savedChoice;
                }
            } catch (error) {
                // Use the system preference when browser storage is unavailable.
            }
            const prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
            const mobileViewport = window.matchMedia('(max-width: 760px)').matches;
            const useSystemTheme = mobileViewport || choice === 'system';
            document.documentElement.dataset.themeChoice = choice;
            document.documentElement.dataset.theme = useSystemTheme ? (prefersDark ? 'dark' : 'light') : choice;
        })();
    </script>
    <meta name="viewport" content="width=device-width, initial-scale=1"/>
    <meta name="description" content="Request an invitation to the Goowee community."/>
    <title>Community — Goowee</title>
    <link rel="icon" type="image/png" href="images/brand/avatar.png"/>
    <link rel="stylesheet" href="assets/fontawesome/css/all.min.css"/>
    <link rel="stylesheet" href="styles.css"/>
</head>
<body>
<main class="goowee-site">
    <header class="site-header">
        <a class="brand" href="index.html" aria-label="Goowee home">
            <img src="images/brand/avatar.png" alt="Goowee" class="brand-mark"/>
            <span class="brand-name">goowee</span>
        </a>
        <nav class="site-nav" aria-label="Main navigation">
            <a href="quickstart.html"><i class="fa-solid fa-rocket" aria-hidden="true"></i> Quickstart</a>
            <a href="https://www.goowee.org/docs/index.html" target="_blank" rel="noopener noreferrer"><i class="fa-solid fa-book" aria-hidden="true"></i> Docs</a>
            <a href="community.php" aria-current="page"><i class="fa-solid fa-users" aria-hidden="true"></i> Community</a>
            <a class="nav-cta" href="https://github.com/goowee-projects/goowee?tab=readme-ov-file#goowee-elements" target="_blank" rel="noopener noreferrer"><i class="fa-brands fa-github" aria-hidden="true"></i> GitHub</a>
        </nav>
        <div class="theme-switch" role="group" aria-label="Color theme">
            <button type="button" data-theme-choice="system" aria-label="Use system color scheme" title="System" aria-pressed="true"><i class="fa-solid fa-desktop" aria-hidden="true"></i></button>
            <button type="button" data-theme-choice="light" aria-label="Use light theme" title="Light" aria-pressed="false"><i class="fa-solid fa-sun" aria-hidden="true"></i></button>
            <button type="button" data-theme-choice="dark" aria-label="Use dark theme" title="Dark" aria-pressed="false"><i class="fa-solid fa-moon" aria-hidden="true"></i></button>
        </div>
    </header>

    <section class="community-page" aria-labelledby="community-title">
        <div class="community-hero">
            <p class="eyebrow">Goowee Community</p>
            <h1 id="community-title">Get an invitation</h1>
        </div>

        <div class="feature-card community-card">
            <h2>Request your invite</h2>

            <?php if ($success): ?>
                <p class="community-notice" role="status">Thanks! Your request has been sent. We will email your invitation soon.</p>
            <?php endif; ?>

            <?php if ($errors !== []): ?>
                <div class="community-notice community-error" role="alert">
                    <?php foreach ($errors as $error): ?>
                        <p><?= escapeHtml($error) ?></p>
                    <?php endforeach; ?>
                </div>
            <?php endif; ?>

            <p class="community-card-note">We'd love to have you join our team on Slack. Submit the form below to receive an invitation email from Slack. If you don't already have a Slack account, you'll need to create a free one as part of the process.</p>
            <p class="community-card-login">Already a user? <a href="https://goowee-community.slack.com/" target="_blank" rel="noopener noreferrer">Login here</a>.</p>
            <form class="community-form" action="community.php" method="post">
                <input type="hidden" name="csrf_token" value="<?= escapeHtml($csrfToken) ?>"/>
                <div class="community-honeypot" aria-hidden="true">
                    <label for="website">Leave this field empty</label>
                    <input type="text" id="website" name="website" tabindex="-1" autocomplete="off"/>
                </div>
                <label for="name">
                    Name
                    <input type="text" id="name" name="name" value="<?= escapeHtml($name) ?>" maxlength="100" autocomplete="name" required/>
                </label>
                <label for="email">
                    Email
                    <input type="email" id="email" name="email" value="<?= escapeHtml($email) ?>" maxlength="254" autocomplete="email" required/>
                </label>
                <button class="community-submit" type="submit"><i class="fa-solid fa-paper-plane" aria-hidden="true"></i> Request an invite</button>
            </form>
        </div>
    </section>

    <footer class="site-footer">
        <a class="footer-brand" href="index.html"><img src="images/brand/avatar.png" alt=""/> <span class="brand-name">goowee</span></a>
        <a href="#community-title">Back to top <i class="fa-solid fa-arrow-up" aria-hidden="true"></i></a>
    </footer>
</main>
<script src="theme.js" defer></script>
</body>
</html>
