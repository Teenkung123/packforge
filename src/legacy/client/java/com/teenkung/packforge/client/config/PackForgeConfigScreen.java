package com.teenkung.packforge.client.config;

import com.teenkung.packforge.config.PackForgeCapabilities;
import com.teenkung.packforge.config.PackForgeConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Native legacy renderer for the version-independent config model. */
public final class PackForgeConfigScreen extends Screen {
	private final Screen parent;
	private final PackForgeConfigDraft draft = new PackForgeConfigDraft();
	private final List<PackForgeConfigScreenModel.OptionSpec> availableOptions = PackForgeConfigScreenModel.availableOptions();
	private final List<PackForgeConfigScreenModel.Category> availableCategories = PackForgeConfigScreenModel.availableCategories(PackForgeCapabilities.available());
	private final Map<PackForgeConfigScreenModel.OptionSpec, Boolean> invalidInputs = new java.util.HashMap<>();
	private EditBox searchBox;
	private ConfigList list;
	private Button doneButton;
	private String filter = "";
	private String saveError = "";
	private List<PackForgeConfigScreenModel.RecommendedChange> recommendations;
	private PackForgeConfigScreenModel.Category activeCategory;

	public PackForgeConfigScreen(Screen parent) {
		super(Component.translatable("packforge.config.title"));
		this.parent = parent;
		this.activeCategory = availableCategories.isEmpty() ? null : availableCategories.get(0);
	}

	@Override
	protected void init() {
		if (recommendations != null) {
			initRecommendations();
			return;
		}
		searchBox = new EditBox(this.font, this.width / 2 - 150, 24, 300, 20, Component.translatable("packforge.config.search"));
		searchBox.setHint(Component.translatable("packforge.config.search"));
		searchBox.setValue(filter);
		searchBox.setResponder(value -> {
			filter = value.toLowerCase(Locale.ROOT).trim();
			rebuildList();
		});
		addRenderableWidget(searchBox);

		addCategoryButtons();
		list = new ConfigList(this.minecraft, this.width, this.height - 142, 78, 26);
		addRenderableWidget(list);
		rebuildList();
		addRenderableWidget(Button.builder(Component.translatable("packforge.config.recommended"), button -> {
			recommendations = PackForgeConfigScreenModel.recommendedChanges(draft.working(), availableOptions);
			rebuildWidgets();
		}).bounds(this.width / 2 - 154, this.height - 58, 308, 20).build());

		addRenderableWidget(Button.builder(Component.translatable("packforge.config.reset_all"), button -> {
			draft.resetAll(availableOptions);
			invalidInputs.clear();
			rebuildList();
			updateDoneButton();
		}).bounds(this.width / 2 - 154, this.height - 32, 100, 20).build());
		doneButton = addRenderableWidget(Button.builder(Component.translatable("packforge.config.done"), button -> apply())
			.bounds(this.width / 2 + 54, this.height - 32, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("packforge.config.cancel"), button -> closeWithoutSaving())
			.bounds(this.width / 2 - 50, this.height - 32, 100, 20).build());
		if (!saveError.isEmpty()) {
			addRenderableOnly(new StringWidget(0, this.height - 74, this.width, 12,
				Component.translatable("packforge.config.save_error", saveError).withStyle(ChatFormatting.RED), this.font));
		}
		int titleWidth = this.font.width(this.title);
		addRenderableOnly(new StringWidget((this.width - titleWidth) / 2, 8, titleWidth, 12, this.title, this.font));
		updateDoneButton();
	}

	//? if <1.21 {
	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		renderBackground(graphics);
		super.render(graphics, mouseX, mouseY, partialTick);
	}
	//? }

	private void initRecommendations() {
		addRenderableOnly(new StringWidget(0, 8, this.width, 16,
			Component.translatable("packforge.config.recommended.preview"), this.font));
		addRenderableOnly(new StringWidget(0, 28, this.width, 16,
			Component.translatable("packforge.config.recommended.note"), this.font));
		list = new ConfigList(this.minecraft, this.width, this.height - 100, 52, 26);
		addRenderableWidget(list);
		var preview = PackForgeConfigScreenModel.previewRecommendations(draft.working(), recommendations);
		for (PackForgeConfigScreenModel.RecommendedChange change : recommendations) {
			var text = Component.translatable("packforge.config.recommended.change",
				Component.translatable(change.option().titleKey()), booleanText(change.before()), booleanText(change.after()));
			SectionEntry entry = new SectionEntry(text, this.font);
			entry.label.setTooltip(Tooltip.create(text.copy().append("\n").append(description(change.option(), preview))));
			list.add(entry);
		}
		if (recommendations.isEmpty()) {
			list.add(new SectionEntry(Component.translatable("packforge.config.recommended.empty"), this.font));
		}
		addRenderableWidget(Button.builder(Component.translatable("packforge.config.cancel"), button -> cancelRecommendations())
			.bounds(this.width / 2 - 154, this.height - 32, 150, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("packforge.config.recommended.apply"), button -> {
			for (PackForgeConfigScreenModel.RecommendedChange change : recommendations) change.apply(draft.working());
			cancelRecommendations();
		}).bounds(this.width / 2 + 4, this.height - 32, 150, 20).build()).active = !recommendations.isEmpty();
	}

	private void cancelRecommendations() {
		recommendations = null;
		rebuildWidgets();
	}

	@Override
	public void onClose() {
		if (recommendations != null) {
			cancelRecommendations();
			return;
		}
		closeWithoutSaving();
	}

	private void addCategoryButtons() {
		if (availableCategories.isEmpty()) {
			return;
		}
		int buttonWidth = Math.min(150, (this.width - 36) / availableCategories.size());
		int start = this.width / 2 - (buttonWidth * availableCategories.size() + 6 * (availableCategories.size() - 1)) / 2;
		for (int index = 0; index < availableCategories.size(); index++) {
			PackForgeConfigScreenModel.Category category = availableCategories.get(index);
			int x = start + index * (buttonWidth + 6);
			addRenderableWidget(Button.builder(categoryText(category), button -> {
				activeCategory = category;
				rebuildWidgets();
			}).bounds(x, 50, buttonWidth, 20).build());
		}
	}

	private Component categoryText(PackForgeConfigScreenModel.Category category) {
		return Component.translatable(category.translationKey())
			.withStyle(category == activeCategory ? ChatFormatting.GREEN : ChatFormatting.WHITE);
	}

	private void rebuildList() {
		if (list == null) {
			return;
		}
		// Rebuilding discards each EditBox's raw text. Invalid text was never
		// applied to the draft, so its validation marker must be discarded too.
		invalidInputs.clear();
		list.clear();
		String currentSection = null;
		for (PackForgeConfigScreenModel.OptionSpec option : availableOptions) {
			if (option.category() != activeCategory || !matches(option)) {
				continue;
			}
			if (!option.section().equals(currentSection)) {
				currentSection = option.section();
				list.add(new SectionEntry(Component.translatable(option.sectionKey()), this.font));
			}
			list.add(new OptionEntry(option, this.font));
		}
		if (currentSection == null) {
			list.add(new SectionEntry(Component.translatable(filter.isEmpty() ? "packforge.config.empty" : "packforge.config.no_matches"), this.font));
		}
		updateDoneButton();
	}

	private boolean matches(PackForgeConfigScreenModel.OptionSpec option) {
		if (filter.isEmpty()) {
			return true;
		}
		return option.id().contains(filter)
			|| option.section().contains(filter)
			|| Component.translatable(option.titleKey()).getString().toLowerCase(Locale.ROOT).contains(filter)
			|| Component.translatable(option.descriptionKey()).getString().toLowerCase(Locale.ROOT).contains(filter);
	}

	private void apply() {
		if (hasInvalidInput()) {
			return;
		}
		PackForgeConfig.SaveResult result = draft.apply();
		if (result.successful()) {
			this.minecraft.setScreen(parent);
			return;
		}
		saveError = result.errorMessage();
		rebuildWidgets();
	}

	private void closeWithoutSaving() {
		draft.discard();
		this.minecraft.setScreen(parent);
	}

	private boolean hasInvalidInput() {
		return invalidInputs.values().stream().anyMatch(Boolean::booleanValue);
	}

	private void setInputValidity(PackForgeConfigScreenModel.OptionSpec option, boolean valid) {
		if (valid) {
			invalidInputs.remove(option);
		} else {
			invalidInputs.put(option, true);
		}
		updateDoneButton();
	}

	private void updateDoneButton() {
		if (doneButton != null) {
			doneButton.active = !hasInvalidInput();
		}
	}

	private Component booleanText(boolean value) {
		return Component.translatable(value ? "packforge.config.on" : "packforge.config.off")
			.withStyle(value ? ChatFormatting.GREEN : ChatFormatting.RED);
	}

	private Component description(PackForgeConfigScreenModel.OptionSpec option) {
		return description(option, draft.working());
	}

	private Component description(PackForgeConfigScreenModel.OptionSpec option, PackForgeConfig.Cfg values) {
		var text = Component.translatable(option.descriptionKey()).append("\n")
			.append(Component.translatable(option.applyScope().translationKey()));
		var decision = PackForgeConfigScreenModel.optimizationDecision(values, option);
		if (decision != null && option instanceof PackForgeConfigScreenModel.BooleanOption toggle) {
			text.append("\n").append(Component.translatable("packforge.config.requested_effective",
				booleanText(toggle.get(values)), booleanText(decision.effective()), Component.translatable("packforge.config.owner." + decision.owner().name().toLowerCase(Locale.ROOT))));
			if (!decision.reason().isEmpty()) text.append("\n").append(Component.literal(decision.reason()));
		}
		return text;
	}

	private final class OptionEntry extends ConfigEntry {
		private final PackForgeConfigScreenModel.OptionSpec option;
		private final StringWidget label;
		private final AbstractWidget control;
		private final Button reset;

		OptionEntry(PackForgeConfigScreenModel.OptionSpec option, Font font) {
			this.option = option;
			this.label = new StringWidget(0, 0, 260, 20, Component.translatable(option.titleKey()), font);
			//? if <1.21.11 {
			this.label.alignLeft();
			//? }
			this.label.setTooltip(Tooltip.create(description(option)));
			this.control = createControl(option, font);
			this.reset = Button.builder(Component.translatable("packforge.config.reset"), button -> {
				draft.reset(option);
				invalidInputs.remove(option);
				rebuildList();
				updateDoneButton();
			}).size(56, 20).build();
			this.reset.active = !option.sameValue(draft.working(), new PackForgeConfig.Cfg());
		}

		private AbstractWidget createControl(PackForgeConfigScreenModel.OptionSpec spec, Font font) {
			if (spec instanceof PackForgeConfigScreenModel.BooleanOption option) {
				Button button = Button.builder(booleanText(option.get(draft.working())), widget -> {
					boolean value = !option.get(draft.working());
					option.set(draft.working(), value);
					rebuildList();
				}).size(120, 20).build();
				button.setTooltip(Tooltip.create(description(spec)));
				return button;
			}
			if (spec instanceof PackForgeConfigScreenModel.IntegerOption option) {
				EditBox box = new EditBox(font, 0, 0, 120, 20, Component.translatable(spec.titleKey()));
				box.setValue(Integer.toString(option.get(draft.working())));
				box.setTooltip(Tooltip.create(Component.translatable(spec.descriptionKey())));
				box.setResponder(value -> updateInteger(option, box, value));
				return box;
			}
			PackForgeConfigScreenModel.StringListOption option = (PackForgeConfigScreenModel.StringListOption) spec;
			EditBox box = new EditBox(font, 0, 0, 180, 20, Component.translatable(spec.titleKey()));
			box.setMaxLength(512);
			box.setValue(option.format(draft.working()));
			box.setTooltip(Tooltip.create(Component.translatable(spec.descriptionKey())));
			box.setResponder(value -> {
				option.set(draft.working(), value);
				reset.active = !option.sameValue(draft.working(), new PackForgeConfig.Cfg());
			});
			return box;
		}

		private void updateInteger(PackForgeConfigScreenModel.IntegerOption option, EditBox box, String value) {
			try {
				int parsed = Integer.parseInt(value.trim());
				if (!option.valid(parsed)) {
					setInvalid(box, option);
					return;
				}
				option.set(draft.working(), parsed);
				box.setTextColor(0xE0E0E0);
				reset.active = !option.sameValue(draft.working(), new PackForgeConfig.Cfg());
				setInputValidity(option, true);
			} catch (NumberFormatException exception) {
				setInvalid(box, option);
			}
		}

		private void setInvalid(EditBox box, PackForgeConfigScreenModel.IntegerOption option) {
			box.setTextColor(0xFF5555);
			box.setTooltip(Tooltip.create(Component.translatable(option.descriptionKey()).append("\n")
				.append(Component.literal(option.minimum() + "-" + option.maximum()).withStyle(ChatFormatting.RED))));
			setInputValidity(option, false);
		}

		@Override
		void draw(GuiGraphics graphics, int mouseX, int mouseY, float tickProgress) {
			label.render(graphics, mouseX, mouseY, tickProgress);
			control.render(graphics, mouseX, mouseY, tickProgress);
			reset.render(graphics, mouseX, mouseY, tickProgress);
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return List.of(label, control, reset);
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return List.of(label, control, reset);
		}


		@Override
		void place(int x, int top, int width) {
			int y = top + 3;
			int right = x + width;
			control.setWidth(PackForgeConfigScreenLayout.controlWidth(width, option instanceof PackForgeConfigScreenModel.StringListOption));
			label.setWidth(PackForgeConfigScreenLayout.labelWidth(width, control.getWidth()));
			label.setX(x);
			label.setY(y + 5);
			control.setX(right - control.getWidth() - 64);
			control.setY(y);
			reset.setX(right - 56);
			reset.setY(y);
		}
	}

	private static final class ConfigList extends ContainerObjectSelectionList<ConfigEntry> {
		ConfigList(Minecraft minecraft, int width, int height, int y, int itemHeight) {
			//? if <1.21 {
			super(minecraft, width, y + height, y, y + height, itemHeight);
			// The old list paints beyond its viewport if its top/bottom mask is enabled.
			setRenderTopAndBottom(false);
			//? }
			//? if >=1.21 {
			super(minecraft, width, height, y, itemHeight);
			//? }
			this.centerListVertically = false;
		}

		//? if <=1.21.1 {
		@Override
		protected int getScrollbarPosition() {
			return (this.width + getRowWidth()) / 2 + 4;
		}
		//? }

		void add(ConfigEntry entry) {
			addEntry(entry);
		}

		void clear() {
			clearEntries();
		}

		@Override
		public int getRowWidth() {
			return PackForgeConfigScreenLayout.rowWidth(this.width);
		}
	}

	private abstract static class ConfigEntry extends ContainerObjectSelectionList.Entry<ConfigEntry> {
		abstract void draw(GuiGraphics graphics, int mouseX, int mouseY, float tickProgress);
		abstract void place(int x, int y, int width);

		//? if <1.21.11 {
		@Override
		public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
				int mouseX, int mouseY, boolean hovered, float partialTick) {
			place(left, top, width);
			draw(graphics, mouseX, mouseY, partialTick);
		}
		//? }
		//? if >=1.21.11 {
		@Override
		public void renderContent(GuiGraphics graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
			place(getContentX(), getContentY(), getContentWidth());
			draw(graphics, mouseX, mouseY, partialTick);
		}

		@Override
		public void visitWidgets(java.util.function.Consumer<AbstractWidget> consumer) {
			place(getContentX(), getContentY(), getContentWidth());
			for (GuiEventListener child : children()) consumer.accept((AbstractWidget) child);
		}
		//? }
	}

	private static final class SectionEntry extends ConfigEntry {
		private final StringWidget label;
		private final int textWidth;

		SectionEntry(Component title, Font font) {
			this.label = new StringWidget(0, 0, 260, 20, title, font);
			this.textWidth = font.width(title);
			this.label.setTooltip(Tooltip.create(title));
		}

		@Override
		void draw(GuiGraphics graphics, int mouseX, int mouseY, float tickProgress) {
			label.render(graphics, mouseX, mouseY, tickProgress);
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return List.of(label);
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return List.of(label);
		}


		@Override
		void place(int x, int top, int width) {
			label.setWidth(Math.min(textWidth, width));
			label.setX(x + (width - label.getWidth()) / 2);
			label.setY(top + 5);
		}
	}
}
