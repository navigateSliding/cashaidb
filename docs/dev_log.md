## 2026-07-21
- Picking a sub-domain based on their usability and their difficulty
- Choosing Cash-Aid Distribution App as the sub-domain

## 2026-07-24
- Brainstorming with AI on what high priority features should be implemented and what low priority features that is not mandatory to have but a nice addition
- Filtering and selecting features from the suggestion for future implementation
- Brainstorming with AI to figure out what each tab needs and what data fields should each tab have

## 2026-07-28
- Prompting the AI to create the base and recipient tab of Cash-Aid Distribution App program using Scala, ScalaFX, and DerbyDB with MVC file structure
- Fixing database problem on second run because there is already an existing table with the same name
- Adding sbt -Wunused clean compile

## 2026-07-31
- Prompt the AI to extend the feature of the Cash-Aid Distribution App program to have Village tab with Search, Add, Save, Delete, and Clear button
- Implementing the 'show all recipients from a selected village' feature to the Recipient tab

## 2026-08-03
- Prompting the AI to extend the feature to have Disbursement tab where it can choose a recipient through the dropdown, set the aid amount, and the date of disbursed.
- Removing database migration cause the database will be started fresh on prototype enviroment
- Refining Disbursement to have search button and ability to edit or remove PENDING disbursement while DISTRIBUTED can be CANCELLED as a way to delete them while keeping the history of it

## 2026-08-05
- Implementing Dashboard tab with 5 KPI summary cards (Total recipients, Eligible recipients, Total villages, Total disbursed, Pending disbursements) through read-only repository methods.
- Dashboard tab refreshes every time the tab is selected
- Adding inline validation error label bound with ScalaFX StringProperty across all form input fields instead of toast popups
- Replacing delete and status-changing alert popups with scalafx.scene.control.Alert for confirmation with Yes / No buttons
- Implementing live TableView search filtering on ObservableBuffer as the user types across Recipients, Villages, and Disbursements tabs

## 2026-08-06
- Refining all 4 tabs to have a delay on live search to reduce performance impact
- Making sure the applicaitons does not crash upon error and instead show a user-friendly pop-up error
- Add input validation so that there is no duplicate name in one village or no duplicate national ID for a recipient
- Remove "Search" and "Show All" button on every tab because it is already handled by live search
- Adding dropdown for every single search to choose what category to search

## 2026-08-07
- Refining and Finalizing the code by using Scala 3 idioms for event handler and creating an abstract class to extract shared logic across the repositories
- Implement a feature where pressing enter would create a new data but while selecting a row in the table view it will save it
- Finishing AI reflection and personal reflection

## 2026-08-08
- Starting to create the UML diagram according to the project structure and making a relationship between classes
- Creating README.md
- Creating citations.md

## 2026-08-09
- Polishing and finishing the UML diagram

## 2026-08-10
- Recording demonstration video