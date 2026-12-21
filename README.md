# FoodUs

FoodUs is an Android food diary for logging meals, tracking nutrition and reusing
your own foods and recipes. Jarryd Adaens maintains this personal fork of
[Food You](https://github.com/maksimowiczm/FoodYou) by Mateusz Maksimowicz.

[![Build](https://github.com/JarrydAdaens/FoodUs/actions/workflows/ci.yml/badge.svg?branch=jarryd%2Fmain)](https://github.com/JarrydAdaens/FoodUs/actions/workflows/ci.yml?query=branch%3Ajarryd%2Fmain)
[![GitHub release (latest by date)](https://img.shields.io/github/v/release/JarrydAdaens/FoodUs?color=black&label=Release&logo=github)](https://github.com/JarrydAdaens/FoodUs/releases/latest/)
[![GitHub Repo stars](https://img.shields.io/github/stars/JarrydAdaens/FoodUs?style=flat&logo=github&color=%23f8e444)](https://github.com/JarrydAdaens/FoodUs/stargazers)
[![GitHub forks](https://img.shields.io/github/forks/JarrydAdaens/FoodUs?style=flat&logo=github)](https://github.com/JarrydAdaens/FoodUs/forks)

<div align="center">
    <img src="./metadata/en-US/images/featureGraphic.png" alt="Feature Graphic" />
</div>

## Install and update

Download the signed APK from [FoodUs releases](https://github.com/JarrydAdaens/FoodUs/releases/latest)
and open it on Android. For update tracking in Obtainium, add
`https://github.com/JarrydAdaens/FoodUs` as the GitHub source. Install updates over
the existing release. Back up your diary first. If Android rejects an update,
check the app and signing identity before uninstalling anything.

FoodUs Dev, the public FoodUs release and the original Food You use separate
app storage. Installing one will not move your diary from another.

## Privacy and network access

You can keep a diary without an account. FoodUs saves it on your phone. Android
backup and device transfer settings may also allow copies of app data, including
preferences and credentials. Protect exported files and database copies.

Online searches send queries to food providers. AI and online text recognition
can send your input, including photos, to the selected service. Configure these
services on the device and check the provider's terms and charges before use.

**Experimental MCP server. Use at your own risk.** The server is off by default.
When you start it in Settings, it accepts connections without sign-in, client
permission checks or encryption. Anyone who can reach it can read, change or
delete your data, change settings and download backups. Network observers may
see the traffic. Use only test data on a trusted private network. Never expose
the server to the internet. Stop it when finished. Allowing online providers
for a session also lets clients send inputs to those services at your expense.

## ✨ Features

<br>

<div align="center">
  <img src="metadata/en-US/images/phoneScreenshots/1.png" width="23%" alt="Modular Home Screen"/>
  <img src="metadata/en-US/images/phoneScreenshots/2.png" width="23%" alt="Comprehensive Food Databases"/>
  <img src="metadata/en-US/images/phoneScreenshots/3.png" width="23%" alt="Full Nutrition Tracking"/>
  <img src="metadata/en-US/images/phoneScreenshots/4.png" width="23%" alt="Recipe Creation"/>
</div>

<br>

- 🔒 **Privacy First** – Log meals without a FoodUs account
- 🧩 **Modular Home Screen** – Customize your home view with functional cards that suit your habits
- 📚 **Comprehensive Food Databases** – Seamlessly integrates Open Food Facts, USDA FoodData Central,
  and Swiss Food Composition Database
- 🧪 **Full Nutrition Tracking** – Set and track personalized nutrition targets, monitoring not only
  calories and macros but also vitamins, minerals, and other essential nutrients
- 🍲 **Recipe Creation** – Create custom recipes by combining foods, with nutrition calculated
  instantly
- 🎨 **Material You Design** – Adaptive theming and modern UI
- **Food library** - Find products, recipes and meals together.
- **Flexible logging** - Add food by hand or review AI suggestions before saving.
- **Undo and redo** - Revisit recent edits during the current session.

See the [project design and roadmap](context/design.md) for work in progress.

## 🤝 Contributing

This is a personal fork maintained for private household use, and it is not seeking code
contributions. Issues and ideas for the fork are tracked in
[this repository's issues](https://github.com/JarrydAdaens/FoodUs/issues) and the project's
[context tiers](context/design.md).

To contribute to the original app — translations, feature requests, or bug reports — please go
[upstream to Food You](https://github.com/maksimowiczm/FoodYou#-contributing).

## 💡 Credits

- [Food You](https://github.com/maksimowiczm/FoodYou) by Mateusz Maksimowicz — the upstream
  project this fork is built on. If you find this useful, support the original author on
  [Ko-fi](https://ko-fi.com/maksimowiczm).
- [ReadYou](https://github.com/Ashinch/ReadYou) — upstream's acknowledged inspiration 🙃
- [Icons8](https://icons8.com) — sushi icon 🍣

## ✉️ Contact

- **Fork:** Jarryd Adaens — [jarryd.adaens@outlook.com.au](mailto:jarryd.adaens@outlook.com.au)
- **Upstream:** [maksimowicz.dev@gmail.com](mailto:maksimowicz.dev@gmail.com?subject=Food%20You) ·
  [Discord](https://discord.gg/MuF6VZjufn)

## 📜 License

This fork remains under the GNU General Public License v3.0, as required by the upstream license.

```
Copyright (C) 2024-2026 Mateusz Maksimowicz
Modifications Copyright (C) 2026 Jarryd Adaens

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.

You should have received a copy of the GNU General Public License along with this program. If not, see <https://www.gnu.org/licenses/>.
```
