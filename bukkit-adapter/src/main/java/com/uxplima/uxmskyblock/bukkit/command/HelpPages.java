package com.uxplima.uxmskyblock.bukkit.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.bukkit.command.CommandSender;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmlib.command.Cmd;
import com.uxplima.uxmlib.command.Gate;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;

final class HelpPages {

    @FunctionalInterface
    interface Say {
        void say(Audience audience, String key, TagResolver... resolvers);
    }

    private final Messages messages;
    private final Say say;
    private final int pageSize;

    HelpPages(Messages messages, Say say, int pageSize) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.say = Objects.requireNonNull(say, "say must not be null");
        this.pageSize = pageSize;
    }

    int show(CommandSourceStack source, int page, String rootWord, List<ConfiguredCommandTree.Branch> helpBranches) {
        CommandSender sender = source.getSender();
        List<ConfiguredCommandTree.Branch> usable = new ArrayList<>();
        String helpWord = "help";
        for (ConfiguredCommandTree.Branch branch : helpBranches) {
            if (branch.key().equals("help")) {
                helpWord = branch.name();
            }
            if (messages.has("help.commands." + branch.key() + ".description")
                    && (branch.requirement() instanceof Gate gate
                            ? gate.shows(sender)
                            : branch.requirement().test(source))) {
                usable.add(branch);
            }
        }
        int pages = Math.max(1, (usable.size() + pageSize - 1) / pageSize);
        int shown = Math.min(Math.max(1, page), pages);
        say.say(
                sender,
                "help.header",
                Placeholder.unparsed("page", Integer.toString(shown)),
                Placeholder.unparsed("pages", Integer.toString(pages)));
        for (ConfiguredCommandTree.Branch branch :
                usable.subList((shown - 1) * pageSize, Math.min(usable.size(), shown * pageSize))) {
            String usage = "help.commands." + branch.key() + ".usage";
            Component usageLine = messages.has(usage)
                            && !messages.provider().getRaw(usage, "en").isBlank()
                    ? Component.space().append(messages.renderPlain(sender, usage))
                    : Component.empty();
            say.say(
                    sender,
                    "help.entry",
                    Placeholder.unparsed("root", rootWord),
                    Placeholder.unparsed("name", branch.name()),
                    Placeholder.component("usage", usageLine),
                    Placeholder.component(
                            "description",
                            messages.renderPlain(sender, "help.commands." + branch.key() + ".description")));
        }
        if (shown < pages) {
            say.say(
                    sender,
                    "help.next_page",
                    Placeholder.unparsed("root", rootWord),
                    Placeholder.unparsed("help", helpWord),
                    Placeholder.unparsed("page", Integer.toString(shown + 1)));
        }
        return Cmd.OK;
    }
}
