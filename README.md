<p align="center">
  <img src="metadata/en-US/images/featureGraphic.png" alt="FoodUs — Your everyday food diary" width="100%">
</p>

<p align="center">
  <a href="https://github.com/JarrydAdaens/FoodUs/releases/latest"><strong>Download for Android</strong></a>
  &nbsp; · &nbsp; <a href="#install-and-update">Install and update</a>
  &nbsp; · &nbsp; <a href="#private-multiplayer">Private multiplayer</a>
  &nbsp; · &nbsp; <a href="#your-data">Your data</a>
</p>

# FoodUs

FoodUs is an Android food diary for the meals you actually eat. Save your usual breakfast once. Take a photo when lunch is harder to describe. At dinner, see how much room you have left in your daily goals without leaving the log.

**Maintenance mode.** The core diary is complete and receives fixes and updates. This page describes the current source. Check the [release notes](https://github.com/JarrydAdaens/FoodUs/releases) for what’s in your APK.

## A day in FoodUs

<table>
  <tr>
    <td width="25%"><img src="metadata/en-US/images/phoneScreenshots/1.png" alt="Daily goals above a breakfast of berry granola, yoghurt and a flat white"></td>
    <td width="25%"><img src="metadata/en-US/images/phoneScreenshots/2.png" alt="AI review of a salmon rice bowl with grilled salmon selected and a portion of 150 g"></td>
    <td width="25%"><img src="metadata/en-US/images/phoneScreenshots/3.png" alt="Saved meals with their ingredients, portions and actions to edit or load each meal"></td>
    <td width="25%"><img src="metadata/en-US/images/phoneScreenshots/4.png" alt="Monthly calendar with coloured markers for days with logged food"></td>
  </tr>
  <tr align="center">
    <td><b>Check your goals</b></td>
    <td><b>Review a photo</b></td>
    <td><b>Reuse a meal</b></td>
    <td><b>Look back</b></td>
  </tr>
</table>

<sub>Captured on a Samsung Galaxy A05s with sample diary entries. The AI example uses a generated meal photo and simulated estimates.</sub>

## Features

- **Log at your own pace.** Search by name, scan a barcode or use Quick Add. A short note can hold your place until you know the details.
- **Keep a personal library.** Find products, recipes and saved meals together. A recipe combines ingredients and calculates nutrition per serving. A saved meal puts several foods back in your diary as separate entries.
- **Fix mistakes quickly.** Move or copy a meal to another day, change a portion, or undo and redo recent edits during the current session.
- **Track more than calories.** Set daily goals for protein, fat and carbohydrates, and review vitamins and minerals when the food data includes them. Calendar dots show which days you logged and how they compare with your calorie goal.

### AI and nutrition labels

Describe lunch in a sentence or take a photo. For a salmon bowl, you can keep the fish and rice, deselect the salad you didn’t eat and correct each portion before saving. You can also scan a nutrition label and review the numbers against the packaging.

AI is optional. Choose a provider and model in Settings, enter your own key and adjust the instructions if you like. Treat the results as estimates. **[IN PROGRESS]** Work continues on the OCR.space integration and on comparing estimates across providers.

## Private multiplayer

**[IN PROGRESS]** The goal is to log a shared dinner once. Profiles and the notification centre are in place. Work continues on connecting to a private household service. Sharing between phones is still unavailable.

| Status | How sharing will work |
| --- | --- |
| **[PLANNED]** Friends and circles | Exchange friend codes and choose who belongs to each circle. |
| **[PLANNED]** Share a meal | Choose which entries to send. Each person gets an independent copy and can change their own portion. |
| **[PLANNED]** Inner Circle | Meals shared by trusted people go straight into the diary on the original day. |
| **[PLANNED]** Outer Circle | Review a suggestion before it counts towards your totals. Accept it or dismiss it. |

The [household sharing design](context/milestones/milestone-3.md) covers individual entries. Friends won’t be able to browse your diary.

**[PLANNED] FoodUs Wrapped** will look back at your own log. The [reflection roadmap](context/milestones/milestone-4.md) also covers ratings for how filling and convenient you find different meals.

## Install and update

1. Download the signed APK from the [latest FoodUs release](https://github.com/JarrydAdaens/FoodUs/releases/latest) on Android 9 or later. Open the APK and follow Android’s installation prompts.
2. For update notifications through Obtainium, add `https://github.com/JarrydAdaens/FoodUs` as a GitHub source.
3. Back up your diary before updating. Install the new APK over the existing release. If Android rejects the update, check the app and signing identity before uninstalling anything.

FoodUs, FoodUs Dev and the original Food You have separate app storage. Installing one won’t transfer a diary from another.

## Your data

You can use the diary without an account. FoodUs stores your log on the phone and never copies it to Google cloud backup.

If you set up a new phone with Android's device transfer, your diary comes across, but your settings do not: daily goals, preferences and any AI or OCR keys must be entered again. On Android 11 and older, nothing is backed up or transferred at all, because that Android version cannot tell a cloud backup apart from a direct transfer. Use the app's own export and import to move data in those cases. Protect exported files and database copies.

Food searches can send queries to online databases. AI and online label recognition can send text or photos to your chosen provider. Check its terms and charges before use.

> [!WARNING]
> **Experimental MCP server · [IN PROGRESS]**
>
> This optional developer tool connects clients such as Codex to FoodUs. It’s separate from household sharing and off by default. There’s **no sign-in, client permission check or encryption**. Anyone who can reach the running server can read, change or delete data, change settings and download backups. Others on the network may see the traffic.
>
> Use it at your own risk, with test data on a trusted private network. Never expose it to the internet. Allowing online providers for a session lets clients submit data at your expense. Stop the server when you’re done.

## Project and credits

Jarryd Adaens maintains FoodUs as a personal fork of [Food You](https://github.com/maksimowiczm/FoodYou) by Mateusz Maksimowicz. [Report an issue](https://github.com/JarrydAdaens/FoodUs/issues) or [contact the maintainer](mailto:jarryd.adaens@outlook.com.au). Please leave diary data, backups and API keys out of public reports.

See the [roadmap](context/design.md#milestones-index) and [build workflow](.github/workflows/ci.yml). The project isn’t currently seeking code contributions.

Thanks to [Mateusz Maksimowicz](https://ko-fi.com/maksimowiczm) for the original app, [ReadYou](https://github.com/Ashinch/ReadYou) for design inspiration and [Icons8](https://icons8.com) for the original sushi artwork.

## License

Copyright © 2024–2026 Mateusz Maksimowicz. Modifications © 2026 Jarryd Adaens.

You may redistribute and modify FoodUs under the [GNU General Public License](LICENSE), version 3 or any later version. FoodUs comes without warranty.
